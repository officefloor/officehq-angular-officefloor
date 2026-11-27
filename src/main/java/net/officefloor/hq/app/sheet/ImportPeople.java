package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Import lines of name,grade,terms,contact, adding a person per line, in order (terms and contact may be absent
 * or blank; blank lines are skipped). Every line is checked first with the person form's rules, and a name or
 * contact repeated within the import is refused: if any line fails, nothing is added. Each person is added as the
 * person form adds them (PERSON_ADDED, then ROLLUP). Responds with the sheet and how many people were added.
 */
public class ImportPeople {
    private record Line(String name, String grade, Integer terms, String contact) {
    }

    public void importPeople(@PathVariable("sheetId") String sheetId, @RequestBody ImportPeopleRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<ImportPeopleResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String text = request == null || request.text() == null ? "" : request.text();
        store.ensure(id);
        synchronized (store) {
            List<Line> lines = new ArrayList<>();
            Set<String> names = new HashSet<>();
            Set<String> contacts = new HashSet<>();
            int n = 0;
            for (String raw : text.split("\\r?\\n", -1)) {
                n++;
                if (raw.isBlank()) {
                    continue;
                }
                try {
                    String[] parts = raw.split(",", 4);
                    if (parts.length < 2) {
                        throw new InvalidSheetException("A line must be name,grade,terms,contact.");
                    }
                    PersonRequest person = new PersonRequest(parts[0], parts[1], null, null,
                            parts.length > 2 ? parts[2] : "", parts.length > 3 ? parts[3] : "");
                    String name = People.name(person);
                    String grade = People.grade(person);
                    Integer terms = People.terms(person);
                    String contact = People.contact(person);
                    store.checkNewPerson(id, name, contact);
                    if (!names.add(name.toLowerCase(Locale.ROOT))) {
                        throw new InvalidSheetException("The name " + name + " is given twice in this import.");
                    }
                    if (contact != null && !contacts.add(contact)) {
                        throw new InvalidSheetException("The contact " + contact + " is given twice in this import.");
                    }
                    lines.add(new Line(name, grade, terms, contact));
                } catch (InvalidSheetException e) {
                    throw new InvalidSheetException("Line " + n + ": " + e.getMessage());
                }
            }
            if (lines.isEmpty()) {
                throw new InvalidSheetException("Paste at least one line of name,grade,terms,contact.");
            }
            for (Line l : lines) {
                Rollup before = Rollup.of(id, store);
                store.addPerson(id, l.name(), l.grade(), l.terms(), l.contact());
                List<String> fields = new ArrayList<>(List.of("name=" + l.name(), "grade=" + l.grade()));
                if (l.terms() != null) {
                    fields.add("terms=" + l.terms());
                }
                if (l.contact() != null) {
                    fields.add("contact=" + l.contact());
                }
                audit.record(AuditLines.line("PERSON_ADDED", id, user, fields.toArray(String[]::new)));
                Rollup.record(before, id, user, store, audit);
            }
            response.send(new ImportPeopleResponse(SheetResponse.of(id, store), lines.size()));
        }
    }
}
