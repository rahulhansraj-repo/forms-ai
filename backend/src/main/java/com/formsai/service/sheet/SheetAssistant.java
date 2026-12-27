package com.formsai.service.sheet;

import com.fasterxml.jackson.databind.JsonNode;
import com.formsai.exception.AiException;
import com.formsai.model.sheet.SheetAction.Kind;
import com.formsai.model.sheet.SheetOperation;
import com.formsai.model.sheet.SheetOperation.CreateSpreadsheet;
import com.formsai.model.sheet.SheetOperation.GetSpreadsheet;
import com.formsai.model.sheet.SheetOperation.ReadRange;
import com.formsai.model.sheet.SheetOperation.UpdateRecord;
import com.formsai.model.sheet.SheetTable;
import com.formsai.service.ai.AiContext;
import com.formsai.service.ai.AiOutput;
import com.formsai.service.ai.AiProvider;
import com.formsai.util.Json;
import com.formsai.util.Text;
import com.formsai.validation.SheetDefinitions;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class SheetAssistant {

    private static final Logger log = LoggerFactory.getLogger(SheetAssistant.class);
    private static final int MAX_SUMMARY_LENGTH = 1500;
    private static final String DEFAULT_QUESTION = "Could you describe the Google Sheets change a little more precisely?"
            + " Mentioning tab, column or range names helps.";

    public record Plan(String summary, List<SheetOperation> operations, String clarificationQuestion) {

        public boolean needsClarification() {
            return operations.isEmpty();
        }
    }

    private final AiProvider ai;

    SheetAssistant(AiProvider ai) {
        this.ai = ai;
    }

    public Plan plan(Kind kind, String instruction, AiContext context) {
        JsonNode output = AiOutput.parse(SheetDefinitions.PLAN, ai.planSheetAction(instruction, kind, context), "Google Sheets plan");
        Plan plan = Json.convert(output, Plan.class);
        if (plan.needsClarification()) {
            return new Plan(plan.summary(), List.of(),
                    plan.clarificationQuestion() == null ? DEFAULT_QUESTION : plan.clarificationQuestion());
        }
        requireAllowed(kind, plan.operations());
        return new Plan(plan.summary(),
                plan.operations().stream().map(operation -> markExplicitRange(operation, instruction)).toList(), null);
    }

    String summarize(String instruction, String spreadsheetTitle, SheetTable table) {
        if (table.values().isEmpty()) {
            return null;
        }
        try {
            String summary = Text.trim(ai.summarizeSheetData(instruction, spreadsheetTitle, table, new TableWording(table).label()));
            return summary.isEmpty() ? null : Text.head(summary, MAX_SUMMARY_LENGTH);
        } catch (RuntimeException error) {
            log.warn("Google Sheets summary failed: {}", error.getMessage());
            return null;
        }
    }

    private static SheetOperation markExplicitRange(SheetOperation operation, String instruction) {
        if (!(operation instanceof ReadRange read)) {
            return operation;
        }
        Pattern mention = Pattern.compile("(^|[^A-Z0-9])" + Pattern.quote(read.range()) + "($|[^A-Z0-9])");
        return mention.matcher(Text.upper(instruction)).find() ? read.markExplicit() : read;
    }

    private static void requireAllowed(Kind kind, List<SheetOperation> operations) {
        List<CreateSpreadsheet> creations = operations.stream()
                .filter(CreateSpreadsheet.class::isInstance).map(CreateSpreadsheet.class::cast).toList();
        long reads = operations.stream()
                .filter(operation -> operation instanceof ReadRange || operation instanceof GetSpreadsheet).count();
        List<String> problems = new ArrayList<>();
        if (kind == Kind.CREATE && (creations.size() != 1 || !(operations.get(0) instanceof CreateSpreadsheet) || reads > 0)) {
            problems.add("a new spreadsheet plan must start with exactly one CREATE_SPREADSHEET and contain no reads");
        }
        if (kind == Kind.MODIFY && (!creations.isEmpty() || reads > 0)) {
            problems.add("a change plan cannot create or read spreadsheets");
        }
        if (kind != Kind.MODIFY && operations.stream().anyMatch(UpdateRecord.class::isInstance)) {
            problems.add("records can only be updated by a change plan");
        }
        if (kind == Kind.READ && reads != operations.size()) {
            problems.add("a read plan can only read");
        }
        if (!creations.isEmpty() && hasDuplicateTitles(creations.get(0))) {
            problems.add("tab titles must be unique");
        }
        if (!problems.isEmpty()) {
            throw AiException.rejected("The Google Sheets plan could not be used.", Map.of("problems", problems));
        }
    }

    private static boolean hasDuplicateTitles(CreateSpreadsheet creation) {
        return creation.tabs().stream().map(tab -> Text.lower(tab.title())).distinct().count() != creation.tabs().size();
    }
}
