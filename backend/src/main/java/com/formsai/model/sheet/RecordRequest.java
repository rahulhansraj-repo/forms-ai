package com.formsai.model.sheet;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.formsai.util.Words;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record RecordRequest(String sheet, Subject subject, List<Change> changes, Read read) {

    public enum SubjectKind { VALUE, ROW, PRONOUN }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Subject(SubjectKind kind, String value, String column, Integer row) {

        public static Subject ofValue(String column, String value) {
            return new Subject(SubjectKind.VALUE, value, column, null);
        }

        public static Subject ofRow(int row) {
            return new Subject(SubjectKind.ROW, null, null, row);
        }

        public static Subject ofPronoun() {
            return new Subject(SubjectKind.PRONOUN, null, null, null);
        }

        public boolean namesValue() {
            return kind == SubjectKind.VALUE;
        }

        public boolean sameAs(Subject other) {
            if (kind != other.kind) {
                return false;
            }
            return namesValue() ? Words.same(value, other.value) : java.util.Objects.equals(row, other.row);
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Change(String column, String value, String from) {
    }

    public record Read(List<String> fields, boolean confident) {
    }

    public static RecordRequest update(String sheet, Subject subject, List<Change> changes) {
        return new RecordRequest(sheet, subject, changes, null);
    }

    public static RecordRequest question(Subject subject, List<String> fields, boolean confident) {
        return new RecordRequest(null, subject, List.of(), new Read(fields, confident));
    }

    public RecordRequest about(Subject newSubject) {
        return new RecordRequest(sheet, newSubject, changes, read);
    }

    public List<String> columns() {
        return read != null ? read.fields() : changes.stream().map(Change::column).toList();
    }
}
