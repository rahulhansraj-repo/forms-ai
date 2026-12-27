package com.formsai.model.form;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.formsai.util.Text;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

public record FormSchema(String title, String description, List<Section> sections) {

    public record Section(String id, String title, String description, List<Question> questions) {

        public static String newId() {
            return "section_" + shortId();
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Question(String id, QuestionType type, String title, String description, boolean required,
                           List<String> options, Scale scale) {

        private static final List<String> DEFAULT_OPTIONS = List.of("Option 1");
        private static final Scale DEFAULT_SCALE = new Scale(1, 5, "", "");

        public static Question create(QuestionInput input) {
            return new Question("question_" + shortId(), input.type(), Text.trim(input.title()),
                    Text.trim(input.description()), input.required(), input.options(), input.scale()).normalized();
        }

        public Question normalized() {
            List<String> cleanOptions = type.isChoice() ? distinctOptions() : null;
            Scale cleanScale = type == QuestionType.LINEAR_SCALE ? (scale == null ? DEFAULT_SCALE : scale) : null;
            return new Question(id, type, title, description, required, cleanOptions, cleanScale);
        }

        private List<String> distinctOptions() {
            Set<String> seen = new HashSet<>();
            List<String> distinct = new ArrayList<>();
            for (String option : options == null ? List.<String>of() : options) {
                String trimmed = Text.trim(option);
                if (!trimmed.isEmpty() && seen.add(Text.lower(trimmed))) {
                    distinct.add(trimmed);
                }
            }
            return distinct.isEmpty() ? DEFAULT_OPTIONS : List.copyOf(distinct);
        }
    }

    public record Scale(int min, int max, String minLabel, String maxLabel) {
    }

    public Stream<Question> questions() {
        return sections.stream().flatMap(section -> section.questions().stream());
    }

    public int questionCount() {
        return (int) questions().count();
    }

    private static String shortId() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
