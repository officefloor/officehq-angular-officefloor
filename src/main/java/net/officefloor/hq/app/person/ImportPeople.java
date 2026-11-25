package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/people/import: lines of name,grade,terms,contact (terms and contact
 * may be absent or blank; a blank or absent grade is the sheet's default grade, A when that is retired; a retired grade is refused; blank lines are skipped), in order. A line whose name matches a person on
 * the sheet (by name or alias, ignoring case) updates that person as the person form would: their
 * grade is recorded from the sheet's today, and their terms and contact are set when the line gives
 * them (kept when blank), writing PERSON_EDITED. Any other line adds a person as the person form
 * would. Every line is checked first with the form's rules, and a name, person or contact repeated
 * within the paste is refused; one failing line refuses the whole import and nothing is written.
 * Responds with the added and the updated people, each in line order.
 */
public class ImportPeople {

    /** A checked line: the input to write and, for an update, the person it updates. */
    private record Line(PersonInput in, Person existing) {
    }

    public void create(@PathVariable("sheetId") String sheetId, @RequestBody ImportRequest request,
            SheetStore sheets, PersonStore store, Audit audit, Rollup rollup, SettingsStore roles,
            net.officefloor.hq.app.settings.GradeStore grades, ObjectResponse<ImportResult> response) throws InvalidPersonException, PersonConflictException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String text = request == null || request.text() == null ? "" : request.text();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPersonException("Load the sheet first.");
        if (roles.viewer(sheet, user)) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);

        List<Line> lines = new ArrayList<>();
        Set<String> names = new HashSet<>();
        Set<Long> ids = new HashSet<>();
        Set<String> contacts = new HashSet<>();
        String defaultGrade = grades.usable(sheet, roles.defaultGrade(sheet));
        String[] raw = text.split("\\r?\\n|\\r");
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) continue;
            String[] f = raw[i].split(",", -1);
            try {
                if (f.length > 4) throw new InvalidPersonException("Give at most name,grade,terms,contact.");
                PersonInput in = PersonInput.of(new PersonRequest(f[0],
                        f.length > 1 && !f[1].isBlank() ? f[1] : defaultGrade, user, null, null,
                        f.length > 2 ? f[2] : "", f.length > 3 ? f[3] : "", null));
                if (!names.add(in.name().toLowerCase(Locale.ROOT)))
                    throw new InvalidPersonException("The name " + in.name() + " is repeated in the paste.");
                if (in.contact() != null && !contacts.add(in.contact()))
                    throw new InvalidPersonException("The contact " + in.contact() + " is repeated in the paste.");
                Person existing = store.findByName(sheet, in.name());
                if (existing == null) {
                    store.checkAdd(sheet, in);
                    lines.add(new Line(in, null));
                } else {
                    if (!ids.add(existing.id()))
                        throw new InvalidPersonException("The person " + existing.name() + " is repeated in the paste.");
                    PersonInput edit = new PersonInput(existing.name(), in.grade(), user, null,
                            in.terms() != null ? in.terms() : existing.terms(),
                            in.contact() != null ? in.contact() : existing.contact(),
                            PersonInput.stored(existing.tags()));
                    store.checkEdit(sheet, existing, edit);
                    lines.add(new Line(edit, existing));
                }
            } catch (InvalidPersonException e) {
                throw new InvalidPersonException("Line " + (i + 1) + ": " + e.getMessage());
            }
        }
        if (lines.isEmpty()) throw new InvalidPersonException("Paste at least one line of name,grade,terms,contact.");

        List<Person> added = new ArrayList<>();
        List<Person> updated = new ArrayList<>();
        for (Line line : lines) {
            PersonInput in = line.in();
            Rollup.Snapshot before = rollup.snapshot(sheet);
            if (line.existing() == null) {
                Person saved = store.add(sheet, in);
                List<String> fields = new ArrayList<>(List.of("name=" + saved.name(), "grade=" + saved.grade()));
                if (saved.terms() != null) fields.add("terms=" + saved.terms());
                if (in.contact() != null) fields.add("contact=" + in.contact());
                audit.change("PERSON_ADDED", sheet, in.user(), fields.toArray(String[]::new));
                rollup.audit(sheet, in.user(), before);
                added.add(saved);
            } else {
                Person was = store.find(sheet, line.existing().id());
                if (was == null) throw new InvalidPersonException("No such person on this sheet.");
                Person saved = store.update(sheet, was.id(), was.version(), in, today, true);
                if (saved == null) throw new InvalidPersonException("No such person on this sheet.");
                List<String> fields = new ArrayList<>(List.of("name=" + saved.name(), "grade=" + saved.grade()));
                if (!Objects.equals(was.terms(), saved.terms()))
                    fields.add("terms=" + (saved.terms() == null ? "" : saved.terms()));
                if (!Objects.equals(was.contact(), in.contact()))
                    fields.add("contact=" + (in.contact() == null ? "" : in.contact()));
                audit.change("PERSON_EDITED", sheet, in.user(), fields.toArray(String[]::new));
                rollup.audit(sheet, in.user(), before);
                updated.add(saved);
            }
        }
        response.send(new ImportResult(added, updated));
    }
}
