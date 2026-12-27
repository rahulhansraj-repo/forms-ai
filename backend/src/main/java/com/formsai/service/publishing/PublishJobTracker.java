package com.formsai.service.publishing;

import com.formsai.exception.AppException;
import com.formsai.model.publishing.PublishJob;
import com.formsai.model.publishing.PublishJob.Step;
import com.formsai.repository.PublishingRepository;
import com.formsai.util.AppClock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class PublishJobTracker {

    private static final Duration STALE_AFTER = Duration.ofMinutes(5);
    private static final String GENERIC_FAILURE =
            "Something went wrong while creating the Google Form. Your draft is safe, so you can try again.";
    private static final String INTERRUPTED_FAILURE =
            "The previous attempt was interrupted. Your draft is safe, so you can try again.";

    private final PublishingRepository repository;
    private final AppClock clock;

    PublishJobTracker(PublishingRepository repository, AppClock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    PublishJob begin(UUID draftId, UUID versionId) {
        repository.findRunningJob(versionId).ifPresent(this::releaseIfStale);
        PublishJob job = PublishJob.start(draftId, versionId, clock.now());
        repository.insertJob(job);
        return job;
    }

    PublishJob advance(PublishJob job, Step step) {
        return save(job.advanceTo(step, clock.now()));
    }

    PublishJob succeed(PublishJob job) {
        return save(job.succeed(clock.now()));
    }

    PublishJob fail(PublishJob job, RuntimeException error) {
        return save(job.fail(error instanceof AppException ? error.getMessage() : GENERIC_FAILURE, clock.now()));
    }

    private void releaseIfStale(PublishJob running) {
        Instant now = clock.now();
        if (Duration.between(running.updatedAt(), now).compareTo(STALE_AFTER) < 0) {
            throw PublishingRepository.alreadyRunning();
        }
        save(running.fail(INTERRUPTED_FAILURE, now));
    }

    private PublishJob save(PublishJob job) {
        repository.updateJob(job);
        return job;
    }
}
