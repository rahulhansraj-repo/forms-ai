package com.formsai.service.publishing;

import com.formsai.client.google.GoogleFormSnapshot;
import com.formsai.client.google.GoogleFormsClient;
import com.formsai.dto.response.MessageView;
import com.formsai.dto.response.PublicationView;
import com.formsai.dto.response.PublishResponse;
import com.formsai.exception.AppException;
import com.formsai.exception.ErrorCode;
import com.formsai.exception.GoogleAuthException;
import com.formsai.model.chat.Message;
import com.formsai.model.chat.Message.PublishedForm;
import com.formsai.model.form.FormDraft;
import com.formsai.model.form.FormSchema;
import com.formsai.model.form.FormVersion;
import com.formsai.model.publishing.CreatedGoogleForm;
import com.formsai.model.publishing.PublishJob;
import com.formsai.model.publishing.PublishJob.Step;
import com.formsai.repository.FormRepository;
import com.formsai.repository.PublishingRepository;
import com.formsai.service.chat.ChatNotifier;
import com.formsai.service.form.FormService;
import com.formsai.service.form.FormValidator;
import com.formsai.service.google.GoogleAccountService;
import com.formsai.util.AppClock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class PublishingService {

    private static final String SUCCESS_MESSAGE = "Google Form created successfully. Your form is ready.";

    private final class Attempt {

        private PublishJob job;

        private Attempt(PublishJob job) {
            this.job = job;
        }

        private <T> T step(Step step, Supplier<T> work) {
            job = tracker.advance(job, step);
            return work.get();
        }

        private void run(Step step, Runnable work) {
            job = tracker.advance(job, step);
            work.run();
        }
    }

    private record Completion(CreatedGoogleForm form, Message message) {
    }

    private final FormService forms;
    private final FormRepository formRepository;
    private final FormValidator validator;
    private final GoogleAccountService googleAccounts;
    private final GoogleFormsClient googleForms;
    private final PublishingRepository repository;
    private final PublishJobTracker tracker;
    private final ChatNotifier chat;
    private final TransactionTemplate transactions;
    private final AppClock clock;

    PublishingService(FormService forms, FormRepository formRepository, FormValidator validator,
                      GoogleAccountService googleAccounts, GoogleFormsClient googleForms, PublishingRepository repository,
                      PublishJobTracker tracker, ChatNotifier chat, TransactionTemplate transactions, AppClock clock) {
        this.forms = forms;
        this.formRepository = formRepository;
        this.validator = validator;
        this.googleAccounts = googleAccounts;
        this.googleForms = googleForms;
        this.repository = repository;
        this.tracker = tracker;
        this.chat = chat;
        this.transactions = transactions;
        this.clock = clock;
    }

    public PublishResponse publish(UUID userId, UUID draftId, UUID versionId) {
        FormDraft draft = forms.requireOwned(draftId, userId);
        FormVersion version = forms.requireVersion(draft, versionId);
        if (!draft.isCurrentVersion(versionId)) {
            throw FormService.versionConflict(
                    "Your draft changed. Review the latest version before creating the Google Form.", draft);
        }
        if (repository.findForm(versionId).filter(CreatedGoogleForm::isComplete).isPresent()) {
            return new PublishResponse(describeLatest(draftId).orElse(null), null);
        }
        googleAccounts.requireConnected(userId);
        Attempt attempt = new Attempt(tracker.begin(draftId, versionId));
        try {
            return run(attempt, userId, draft, version);
        } catch (RuntimeException error) {
            throw explainFailure(error, tracker.fail(attempt.job, error), draft, version);
        }
    }

    public Optional<PublicationView> describeLatest(UUID draftId) {
        return repository.findLatestJob(draftId)
                .map(job -> PublicationView.of(job, repository.findForm(job.versionId()).orElse(null)));
    }

    private PublishResponse run(Attempt attempt, UUID userId, FormDraft draft, FormVersion version) {
        FormSchema schema = attempt.step(Step.VALIDATE_SCHEMA, () -> validator.validate(version.schema()));
        attempt.run(Step.LOAD_CONNECTION, () -> googleAccounts.requireConnected(userId));
        String token = attempt.step(Step.ENSURE_CREDENTIALS, () -> googleAccounts.accessTokenFor(userId));
        CreatedGoogleForm form = attempt.step(Step.CREATE_FORM, () -> createOrResume(token, version));
        attempt.run(Step.ADD_ITEMS, () -> googleForms.replaceItems(token, form.googleFormId(), schema));
        attempt.run(Step.APPLY_SETTINGS, () -> googleForms.applySettings(token, form.googleFormId(), schema));
        GoogleFormSnapshot snapshot = attempt.step(Step.RETRIEVE_FORM, () -> googleForms.readForm(token, form.googleFormId()));
        attempt.run(Step.VERIFY_FORM, () -> GoogleFormVerifier.requireMatch(version, snapshot));
        Completion completion = attempt.step(Step.PERSIST_RESULT,
                () -> transactions.execute(status -> complete(draft, version, form, snapshot)));
        PublishJob succeeded = tracker.succeed(attempt.job);
        return new PublishResponse(PublicationView.of(succeeded, completion.form()), MessageView.of(completion.message(), null));
    }

    private CreatedGoogleForm createOrResume(String accessToken, FormVersion version) {
        return repository.findForm(version.id()).orElseGet(() -> {
            String googleFormId = googleForms.createForm(accessToken, version.schema().title());
            CreatedGoogleForm form = CreatedGoogleForm.begin(version.draftId(), version.id(), googleFormId, clock.now());
            repository.insertForm(form);
            return form;
        });
    }

    private Completion complete(FormDraft draft, FormVersion version, CreatedGoogleForm form, GoogleFormSnapshot snapshot) {
        Instant now = clock.now();
        CreatedGoogleForm completed = form.complete(snapshot.responderUrl(), snapshot.editUrl(), now);
        repository.updateForm(completed);
        formRepository.updateDraft(forms.lockDraft(draft.id()).markPublished(now));
        PublishedForm link = new PublishedForm(completed.id(), version.schema().title(), version.versionNumber(),
                completed.responderUrl(), completed.editUrl());
        return new Completion(completed, chat.postPublication(draft.conversationId(), SUCCESS_MESSAGE, link));
    }

    private RuntimeException explainFailure(RuntimeException error, PublishJob failed, FormDraft draft, FormVersion version) {
        if (error instanceof GoogleAuthException) {
            return error;
        }
        Message message = chat.postPublication(draft.conversationId(),
                ("The Google Form for version %d could not be created. %s Your draft and its versions are safe. "
                        + "Open the preview and click Create GForm to try again.").formatted(version.versionNumber(), failed.error()),
                null);
        return new AppException(ErrorCode.PUBLISH_FAILED, failed.error(),
                Map.of("publication", PublicationView.of(failed, null), "message", MessageView.of(message, null)), error);
    }
}
