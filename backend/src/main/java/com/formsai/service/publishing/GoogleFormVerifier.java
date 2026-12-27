package com.formsai.service.publishing;

import com.formsai.client.google.GoogleFormMapper;
import com.formsai.client.google.GoogleFormSnapshot;
import com.formsai.client.google.GoogleFormSnapshot.Item;
import com.formsai.client.google.GoogleFormSnapshot.ItemKind;
import com.formsai.client.google.GoogleFormSnapshot.Question;
import com.formsai.exception.AppException;
import com.formsai.exception.ErrorCode;
import com.formsai.model.form.FormSchema;
import com.formsai.model.form.FormVersion;
import com.formsai.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class GoogleFormVerifier {

    private static final int REPORTED_MISMATCHES = 3;

    private GoogleFormVerifier() {
    }

    static void requireMatch(FormVersion version, GoogleFormSnapshot snapshot) {
        FormSchema form = version.schema();
        List<Item> expected = GoogleFormMapper.toItems(form).stream().map(GoogleFormMapper::toSnapshotItem).toList();
        List<String> mismatches = new ArrayList<>();
        if (!Text.trim(form.title()).equals(snapshot.title())) {
            mismatches.add("the form title differs");
        }
        if (!Text.trim(form.description()).equals(snapshot.description())) {
            mismatches.add("the form description differs");
        }
        compareItems(expected, snapshot.items(), mismatches);
        if (mismatches.isEmpty()) {
            return;
        }
        long actualSections = 1 + count(snapshot.items(), ItemKind.PAGE_BREAK);
        long actualQuestions = count(snapshot.items(), ItemKind.QUESTION);
        throw new AppException(ErrorCode.PUBLISH_FAILED, ("The Google Form did not match version %d: expected %d sections and %d "
                + "questions, found %d sections and %d questions (%s).").formatted(version.versionNumber(), form.sections().size(),
                form.questionCount(), actualSections, actualQuestions,
                String.join("; ", mismatches.subList(0, Math.min(REPORTED_MISMATCHES, mismatches.size())))),
                Map.of("mismatches", mismatches), null);
    }

    private static long count(List<Item> items, ItemKind kind) {
        return items.stream().filter(item -> item.kind() == kind).count();
    }

    private static void compareItems(List<Item> expected, List<Item> actual, List<String> mismatches) {
        if (expected.size() != actual.size()) {
            mismatches.add("expected " + expected.size() + " items but found " + actual.size());
        }
        for (int index = 0; index < Math.max(expected.size(), actual.size()); index++) {
            if (index >= expected.size()) {
                mismatches.add("unexpected item %d “%s”".formatted(index + 1, actual.get(index).title()));
            } else if (index >= actual.size()) {
                mismatches.add("item %d “%s” is missing".formatted(index + 1, expected.get(index).title()));
            } else {
                String label = "item %d “%s”".formatted(index + 1, expected.get(index).title());
                compareItem(label, expected.get(index), actual.get(index), mismatches);
            }
        }
    }

    private static void compareItem(String label, Item wanted, Item found, List<String> mismatches) {
        if (wanted.kind() != found.kind()) {
            mismatches.add(label + " is a " + Text.lower(found.kind().name()) + " instead of a " + Text.lower(wanted.kind().name()));
            return;
        }
        if (!wanted.title().equals(found.title())) {
            mismatches.add(label + " has the title “" + found.title() + "”");
        }
        if (!wanted.description().equals(found.description())) {
            mismatches.add(label + " has a different description");
        }
        if (wanted.question() != null && found.question() != null) {
            compareQuestion(label, wanted.question(), found.question(), mismatches);
        }
    }

    private static void compareQuestion(String label, Question wanted, Question found, List<String> mismatches) {
        if (!wanted.kind().equals(found.kind())) {
            mismatches.add(label + " has the wrong question type");
        }
        if (wanted.required() != found.required()) {
            mismatches.add(label + " should be " + (wanted.required() ? "required" : "optional"));
        }
        if (!wanted.options().equals(found.options())) {
            mismatches.add(label + " has different options");
        }
        if (!Objects.equals(wanted.scale(), found.scale())) {
            mismatches.add(label + " has a different scale");
        }
    }
}
