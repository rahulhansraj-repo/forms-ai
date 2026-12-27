package com.formsai.service.sheet.record;

import static com.formsai.model.sheet.SheetGrid.cell;
import static com.formsai.service.sheet.record.RecordResult.clarify;
import static com.formsai.service.sheet.record.RecordWording.sentences;
import static com.formsai.util.Text.quoted;

import com.formsai.exception.GoogleAuthException;
import com.formsai.exception.SheetsException;
import com.formsai.model.sheet.RecordMemory;
import com.formsai.model.sheet.RecordMemory.KnownRecord;
import com.formsai.model.sheet.RecordMemory.PendingRequest;
import com.formsai.model.sheet.RecordRequest;
import com.formsai.model.sheet.RecordRequest.Change;
import com.formsai.model.sheet.RecordRequest.Subject;
import com.formsai.model.sheet.SheetGrid;
import com.formsai.model.sheet.SheetOperation.FieldChange;
import com.formsai.model.sheet.SheetOperation.RecordMatch;
import com.formsai.model.sheet.SheetOperation.RecordTarget;
import com.formsai.model.sheet.SheetOperation.ResolvedChange;
import com.formsai.model.sheet.SheetOperation.UpdateRecord;
import com.formsai.model.sheet.SheetSession;
import com.formsai.model.sheet.SheetTable;
import com.formsai.model.sheet.Spreadsheet;
import com.formsai.model.sheet.Spreadsheet.Tab;
import com.formsai.repository.RecordMemoryRepository;
import com.formsai.service.google.GoogleAccountService;
import com.formsai.service.sheet.SpreadsheetReader;
import com.formsai.service.sheet.record.RecordLocator.Ambiguous;
import com.formsai.service.sheet.record.RecordLocator.Found;
import com.formsai.service.sheet.record.RecordLocator.Location;
import com.formsai.service.sheet.record.RecordLocator.Lookup;
import com.formsai.service.sheet.record.RecordLocator.NotFound;
import com.formsai.service.sheet.record.RecordLocator.UnknownColumn;
import com.formsai.util.A1Notation;
import com.formsai.util.AppClock;
import com.formsai.util.Text;
import com.formsai.util.Words;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

@Service
public class RecordService {

    private static final int MAX_SEARCHED_TABS = 10;
    private static final int MAX_SHOWN_COLUMNS = 26;
    private static final String NEEDS_ACCESS = "To look up records, Forms AI needs your Google account with Google Sheets access."
            + " Open Settings → Google, allow Google Sheets, then ask again.";

    private record Target(Lookup lookup, String display, String tab) {
    }

    private record Search(String tab, SheetGrid grid, Location location) {
    }

    private record Match(String tab, SheetGrid grid, Found found, String label, RecordWording wording) {

        private String value(int column) {
            return cell(found.cells(), column);
        }
    }

    private final GoogleAccountService googleAccounts;
    private final SpreadsheetReader reader;
    private final RecordMemoryRepository memories;
    private final AppClock clock;

    RecordService(GoogleAccountService googleAccounts, SpreadsheetReader reader, RecordMemoryRepository memories, AppClock clock) {
        this.googleAccounts = googleAccounts;
        this.reader = reader;
        this.memories = memories;
        this.clock = clock;
    }

    public Optional<RecordResult> prepareUpdate(String message, SheetSession session) {
        List<String> headers = session.spreadsheet().allHeaders();
        RecordMemory memory = memoryOf(session);
        Subject identifier = RecordRequestParser.parseIdentifier(message, headers);
        if (identifier != null && memory.pending() != null) {
            PendingRequest pending = memory.pending();
            return resolve(session, memory, pending.request().about(identifier), pending.verifyName() ? pending.label() : null);
        }
        if (identifier != null && memory.subject() != null) {
            return Optional.of(guarded(() -> confirmIdentity(session, memory, identifier)));
        }
        RecordRequest request = RecordRequestParser.parse(message, headers);
        return request == null ? Optional.empty() : resolve(session, memory, request, null);
    }

    public Optional<RecordResult> answer(String message, SheetSession session) {
        Spreadsheet spreadsheet = session.spreadsheet();
        RecordRequest question = RecordQuestionParser.parse(message, spreadsheet.allHeaders(), spreadsheet.tabTitles());
        return question == null ? Optional.empty() : resolve(session, memoryOf(session), question, null);
    }

    public RecordResult prepareUpdate(UpdateRecord operation, SheetSession session) {
        RecordRequest request = RecordRequest.update(operation.sheet(),
                RecordRequestParser.subjectFor(operation.match().value(), operation.match().column()),
                operation.changes().stream().map(change -> new Change(change.column(), change.value(),
                        change.from() == null || change.from().isEmpty() ? null : change.from())).toList());
        return resolve(session, memoryOf(session), request, null).orElseGet(() -> clarify("That record could not be found."));
    }

    private Optional<RecordResult> resolve(SheetSession session, RecordMemory memory, RecordRequest request, String expectedLabel) {
        String problem = pronounProblem(request.subject(), memory);
        if (problem != null) {
            return Optional.of(clarify(problem));
        }
        return Optional.ofNullable(guarded(() -> {
            Target target = targetOf(request.subject(), memory);
            String tabHint = request.sheet() == null ? target.tab() : request.sheet();
            Search search = search(session, target.lookup(), tabHint, request.columns());
            if (search == null) {
                return noTabs(session);
            }
            RecordWording wording = new RecordWording(search.tab(), search.grid(), target.display());
            if (search.location() instanceof UnknownColumn unknown) {
                return clarify(wording.unknownColumn(unknown.column()));
            }
            if (search.location() instanceof Ambiguous ambiguous) {
                awaitIdentifier(memory, request, target.display(), search.grid(), ambiguous.column());
                return clarify(wording.ambiguous(ambiguous));
            }
            if (search.location() instanceof NotFound notFound) {
                if (request.read() != null && !request.read().confident()) {
                    return null;
                }
                awaitIdentifier(memory, request, target.display(), search.grid(), notFound.column());
                return clarify(wording.notFound(target.lookup(), notFound.column()));
            }
            Found found = (Found) search.location();
            String label = RecordLocator.label(search.grid(), found.cells(), target.display());
            if (expectedLabel != null && !belongsTo(search.grid(), found, expectedLabel)) {
                return clarify(wording.belongsToSomeoneElse(found, label, expectedLabel));
            }
            Match match = new Match(search.tab(), search.grid(), found, label, wording);
            return request.read() == null ? update(match, memory, request.changes()) : describe(match, memory, request.read().fields());
        }));
    }

    private RecordResult describe(Match match, RecordMemory memory, List<String> fields) {
        List<Integer> columns = new ArrayList<>();
        for (String field : fields) {
            Integer column = HeaderMatcher.find(match.grid().headers(), field);
            if (column == null) {
                return clarify(match.wording().unknownColumn(field));
            }
            if (!columns.contains(column)) {
                columns.add(column);
            }
        }
        memories.save(memory.remember(known(match), clock.now()));
        List<String> headers = match.grid().headers();
        String identity = RecordLocator.isNameColumn(headers, match.found().column())
                ? null : match.wording().identity(match.found(), match.label());
        int row = match.found().row();
        int width = Math.min(1 + IntStream.range(0, headers.size()).filter(index -> !headers.get(index).isEmpty()).max().orElse(0),
                MAX_SHOWN_COLUMNS);
        String range = "A" + row + ":" + A1Notation.columnLetters(width - 1) + row;
        String partialMatch = match.wording().partialMatch(match.found());
        if (!columns.isEmpty()) {
            List<String> values = columns.stream().map(column ->
                    headers.get(column) + " is " + (match.value(column).isEmpty() ? "empty" : match.value(column))).toList();
            return new RecordResult.Answer(sentences(identity, partialMatch,
                    match.label() + "'s " + Text.joinNaturally(values) + "."), match.tab(), range, null);
        }
        List<String> cells = match.found().cells();
        List<String> shown = IntStream.range(0, width).mapToObj(index -> index < cells.size() ? cells.get(index) : "").toList();
        SheetTable table = new SheetTable(A1Notation.qualify(match.tab(), range),
                List.of(headers.subList(0, Math.min(width, headers.size())), shown), 2, false, null, new SheetTable.RecordRow(row));
        return new RecordResult.Answer(sentences(identity, partialMatch,
                "Here is " + match.label() + "'s row from " + quoted(match.tab()) + "."), match.tab(), range, table);
    }

    private RecordResult update(Match match, RecordMemory memory, List<Change> requested) {
        KnownRecord known = known(match);
        memories.save(memory.remember(known, clock.now()));
        List<ResolvedChange> changes = new ArrayList<>();
        List<String> unchanged = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        for (Change change : requested) {
            Integer column = HeaderMatcher.find(match.grid().headers(), change.column());
            if (column == null) {
                return clarify(match.wording().unknownColumn(change.column()));
            }
            String header = match.grid().headers().get(column);
            String field = match.label() + "'s " + header;
            String current = match.value(column);
            if (change.value() == null) {
                return clarify("What should " + field + " be? It is currently " + (current.isEmpty() ? "empty" : quoted(current)) + ".");
            }
            if (Words.same(current, change.value())) {
                unchanged.add(field + " is already " + quoted(current) + ".");
                continue;
            }
            if (change.from() != null && !Words.same(change.from(), current)) {
                notes.add(field + " is currently " + quoted(current.isEmpty() ? "empty" : current) + ", not " + quoted(change.from()) + ".");
            }
            changes.add(new ResolvedChange(header, current, change.value()));
        }
        if (changes.isEmpty()) {
            return new RecordResult.Reply(String.join(" ", unchanged) + " Nothing needs to change.", false);
        }
        UpdateRecord operation = new UpdateRecord(match.tab(), new RecordMatch(known.column(), known.value()),
                changes.stream().map(change -> new FieldChange(change.column(), change.to(), change.from())).toList(),
                new RecordTarget(match.found().row(), match.label(), changes));
        String note = sentences(match.wording().identity(match.found(), match.label()), match.wording().partialMatch(match.found()),
                "I found the record and prepared the update.", String.join(" ", notes), String.join(" ", unchanged));
        return new RecordResult.Update(operation, note);
    }

    private RecordResult confirmIdentity(SheetSession session, RecordMemory memory, Subject identifier) {
        KnownRecord subject = memory.subject();
        Lookup lookup = identifier.namesValue()
                ? Lookup.byValue(identifier.column(), identifier.value()) : Lookup.byRow(identifier.row());
        String asked = identifier.namesValue() ? identifier.column() + " " + identifier.value() : "row " + identifier.row();
        Search search = search(session, lookup, subject.tab(), List.of());
        if (search == null) {
            return noTabs(session);
        }
        String tab = quoted(search.tab());
        RecordWording wording = new RecordWording(search.tab(), search.grid(), asked);
        if (search.location() instanceof UnknownColumn unknown) {
            return clarify(wording.unknownColumn(unknown.column()));
        }
        if (search.location() instanceof Ambiguous) {
            return clarify("More than one row in " + tab + " has " + asked + ".");
        }
        if (!(search.location() instanceof Found found)) {
            return clarify("I couldn't find " + asked + " in " + tab + ".");
        }
        String label = RecordLocator.label(search.grid(), found.cells(), subject.label());
        if (!search.tab().equals(subject.tab()) || found.row() != subject.row()) {
            return clarify("In " + tab + ", " + asked + " belongs to " + label + ", not " + subject.label() + ".");
        }
        memories.save(memory.remember(known(new Match(search.tab(), search.grid(), found, label, wording)), clock.now()));
        return new RecordResult.Reply("Got it — " + subject.label() + " is " + (identifier.namesValue() ? "" : "in ") + asked
                + " in " + tab + ".", false);
    }

    private static String pronounProblem(Subject subject, RecordMemory memory) {
        if (subject.kind() != RecordRequest.SubjectKind.PRONOUN) {
            return null;
        }
        if (memory.pending() != null) {
            return "I still need " + memory.pending().label() + "'s ID or row number to find the record.";
        }
        return memory.subject() == null ? "Who do you mean? Please name the person or give their ID." : null;
    }

    private static Target targetOf(Subject subject, RecordMemory memory) {
        return switch (subject.kind()) {
            case ROW -> new Target(Lookup.byRow(subject.row()), "row " + subject.row(), null);
            case VALUE -> new Target(Lookup.byValue(subject.column(), subject.value()), Words.withoutPossessive(subject.value()), null);
            case PRONOUN -> new Target(Lookup.byValue(memory.subject().column(), memory.subject().value()),
                    memory.subject().label(), memory.subject().tab());
        };
    }

    private Search search(SheetSession session, Lookup lookup, String tabHint, List<String> columns) {
        String accessToken = googleAccounts.accessTokenFor(session.userId());
        String spreadsheetId = session.spreadsheet().googleSpreadsheetId();
        List<Tab> tabs = reader.readTabs(accessToken, spreadsheetId);
        Tab hinted = tabHint == null ? null : Tab.find(tabs, tabHint);
        List<Tab> candidates = hinted != null ? List.of(hinted) : tabsToSearch(tabs, session.spreadsheet(), columns);
        Search first = null;
        for (Tab tab : candidates) {
            SheetGrid grid = reader.readGrid(accessToken, spreadsheetId, tab);
            Search search = new Search(tab.title(), grid, RecordLocator.locate(grid, lookup));
            if (search.location() instanceof Found || search.location() instanceof Ambiguous) {
                return search;
            }
            first = first == null ? search : first;
        }
        return first;
    }

    private static List<Tab> tabsToSearch(List<Tab> tabs, Spreadsheet spreadsheet, List<String> columns) {
        List<Tab> covering = tabs.stream().filter(tab -> {
            Tab known = spreadsheet.tabs().stream().filter(other -> other.title().equals(tab.title())).findFirst().orElse(tab);
            return columns.stream().allMatch(column -> HeaderMatcher.find(known.headers(), column) != null);
        }).toList();
        return Stream.concat(covering.stream(), tabs.stream().filter(tab -> !covering.contains(tab)))
                .limit(MAX_SEARCHED_TABS).toList();
    }

    private void awaitIdentifier(RecordMemory memory, RecordRequest request, String display, SheetGrid grid, Integer column) {
        if (request.subject().namesValue()) {
            boolean verifyName = RecordLocator.isNameColumn(grid.headers(), column);
            memories.save(memory.awaitIdentifier(new PendingRequest(request, display, verifyName), clock.now()));
        }
    }

    private static KnownRecord known(Match match) {
        SheetGrid grid = match.grid();
        Found found = match.found();
        Integer key = found.column() != null ? found.column() : RecordLocator.keyColumn(grid, found.cells());
        int column = key == null ? 0 : key;
        Map<String, String> identifiers = new LinkedHashMap<>();
        for (int index = 0; index < grid.headers().size(); index++) {
            String header = grid.headers().get(index);
            if (!match.value(index).isEmpty() && HeaderMatcher.kindOf(header).identifies()) {
                identifiers.put(header, match.value(index));
            }
        }
        String header = column < grid.headers().size() ? grid.headers().get(column) : "";
        return new KnownRecord(match.tab(), header, match.value(column), match.label(), found.row(), identifiers);
    }

    private static boolean belongsTo(SheetGrid grid, Found found, String expectedLabel) {
        Integer name = RecordLocator.firstOfKind(grid.headers(), HeaderMatcher.Kind.NAME);
        return name == null || Words.containsSequence(Words.of(cell(found.cells(), name)), Words.of(expectedLabel));
    }

    private RecordMemory memoryOf(SheetSession session) {
        return session.memory() != null ? session.memory() : RecordMemory.empty(session.conversationId(), session.userId(),
                session.spreadsheet().id(), clock.now());
    }

    private static RecordResult noTabs(SheetSession session) {
        return clarify(quoted(session.spreadsheet().title()) + " has no tabs to search.");
    }

    private static RecordResult guarded(Supplier<RecordResult> work) {
        try {
            return work.get();
        } catch (GoogleAuthException error) {
            return clarify(NEEDS_ACCESS);
        } catch (SheetsException error) {
            return clarify(error.getMessage());
        }
    }
}
