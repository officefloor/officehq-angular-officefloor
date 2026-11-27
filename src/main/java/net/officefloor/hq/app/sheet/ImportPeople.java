package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Import lines of name,grade,terms,contact, in order (a blank grade is the sheet's default grade; terms and contact may be absent or blank; blank lines are
 * skipped). A line whose name matches a person on the sheet (by name or alias, ignoring case and surrounding
 * spaces) updates that person as the person form would: their grade is recorded from the sheet's today, and their
 * terms and contact are set only when the line gives them (PERSON_EDITED, then ROLLUP). Any other line adds a
 * person as the person form adds them (PERSON_ADDED, then ROLLUP). Every line is checked first with the person
 * form's rules, and a name, person or contact repeated within the import is refused: if any line fails, nothing
 * is imported. Responds with the sheet and how many people were added and how many updated.
 */
public class ImportPeople {
    /** A line to import; {@code personId} is the person it updates, null when it adds one. */
    private record Line(Long personId, String name, String grade, Integer terms, String contact) {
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
            String defaultGrade = store.defaultGrade(id);
            List<Line> lines = new ArrayList<>();
            Set<String> names = new HashSet<>();
            Set<String> contacts = new HashSet<>();
            Set<Long> updated = new HashSet<>();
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
                    PersonRequest person = new PersonRequest(parts[0],
                            parts[1].isBlank() ? defaultGrade : parts[1], null, null,
                            parts.length > 2 ? parts[2] : "", parts.length > 3 ? parts[3] : "", null, null);
                    String name = People.name(person);
                    String grade = People.grade(person, store, id);
                    Integer terms = People.terms(person);
                    String contact = People.contact(person);
                    Long pid = store.personIdByName(id, name);
                    if (pid != null) {
                        // an update keeps the person's own name, terms and contact unless the line gives them
                        name = store.personName(id, pid);
                        if (terms == null) {
                            terms = store.personTerms(id, pid);
                        }
                        if (contact == null) {
                            contact = store.personContact(id, pid);
                        }
                        store.checkEditPerson(id, pid, name, contact);
                        store.checkGradeForEdit(id, pid, grade, null);
                        if (!updated.add(pid)) {
                            throw new InvalidSheetException("The person " + name + " is given twice in this import.");
                        }
                    } else {
                        store.checkNewPerson(id, name, contact);
                        store.checkGradeForNewPerson(id, grade);
                    }
                    if (!names.add(name.toLowerCase(Locale.ROOT))) {
                        throw new InvalidSheetException("The name " + name + " is given twice in this import.");
                    }
                    if (contact != null && !contacts.add(contact)) {
                        throw new InvalidSheetException("The contact " + contact + " is given twice in this import.");
                    }
                    lines.add(new Line(pid, name, grade, terms, contact));
                } catch (InvalidSheetException e) {
                    throw new InvalidSheetException("Line " + n + ": " + e.getMessage());
                }
            }
            if (lines.isEmpty()) {
                throw new InvalidSheetException("Paste at least one line of name,grade,terms,contact.");
            }
            int added = 0;
            for (Line l : lines) {
                Rollup before = Rollup.of(id, store);
                if (l.personId() != null) {
                    edit(id, user, store, audit, l);
                    Rollup.record(before, id, user, store, audit);
                    continue;
                }
                added++;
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
            response.send(new ImportPeopleResponse(SheetResponse.of(id, store), added,
                    lines.size() - added));
        }
    }

    /** Update the line's person as the person form would, writing PERSON_EDITED as it does. */
    private static void edit(String id, String user, SheetStore store, Audit audit, Line l)
            throws InvalidSheetException {
        long pid = l.personId();
        Integer termsBefore = store.personTerms(id, pid);
        String contactBefore = store.personContact(id, pid);
        String gradeToday = store.updatePerson(id, pid, l.name(), l.grade(), null, l.terms(), l.contact(), null);
        if (gradeToday == null) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        List<String> fields = new ArrayList<>(List.of("name=" + l.name(), "grade=" + gradeToday));
        if (!Objects.equals(l.terms(), termsBefore)) {
            fields.add("terms=" + (l.terms() == null ? "" : l.terms()));
        }
        if (!Objects.equals(l.contact(), contactBefore)) {
            fields.add("contact=" + (l.contact() == null ? "" : l.contact()));
        }
        audit.record(AuditLines.line("PERSON_EDITED", id, user, fields.toArray(String[]::new)));
    }
}
