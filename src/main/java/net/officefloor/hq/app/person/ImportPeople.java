package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Import people, one per line as name,grade,terms,contact (terms and contact may be absent or blank;
 * blank lines are skipped). Every line is checked with the person form's rules first, and a name or
 * contact repeated within the paste refuses it too: one failing line refuses the whole import and
 * writes nothing. A line whose name matches a person on the sheet (by name or alias, as names are compared)
 * updates that person as the person form's save would: their grade is recorded from the sheet's today
 * (when it changes), and their terms and contact are set when the line gives them. Other lines add a
 * person exactly as the person form would add them. A blank grade takes the sheet's default grade (A unless set). Lines are applied in order.
 */
public class ImportPeople {

    /** A line to apply; {@code existing} is the person it updates, or null when it adds one. */
    private record Line(String name, String grade, Integer terms, String contact, PersonResponse existing) {
    }

    public void importPeople(@PathVariable("sheetId") String sheetId, @RequestBody ImportRequest request,
            SheetRepository sheets, net.officefloor.hq.app.grade.GradeRepository grades, PersonRepository people, Audit audit, Rollup rollup, SettingRepository settings,
            ObjectResponse<ImportResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        String text = request == null || request.text() == null ? "" : request.text();

        List<Line> lines = new ArrayList<>();
        Set<String> names = new HashSet<>();
        Set<String> contacts = new HashSet<>();
        Set<Long> matched = new HashSet<>();
        String defaultGrade = grades.defaultFor(id, settings.defaultGrade(id));
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) continue;
            try {
                String[] f = raw[i].split(",", -1);
                if (f.length < 2 || f.length > 4)
                    throw new InvalidSheetException("Write the line as name,grade,terms,contact.");
                PersonRequest fields = new PersonRequest(by, f[0], f[1].isBlank() ? defaultGrade : f[1], null, null, f.length > 2 ? f[2] : null,
                        f.length > 3 ? f[3] : null);
                String name = PersonFields.name(fields);
                String grade = PersonFields.grade(fields, grades.all(id));
                Integer terms = PersonFields.terms(fields);
                String contact = PersonFields.contact(fields);
                PersonResponse existing = people.findByName(id, name);
                if (existing == null) {
                    PersonFields.unique(people, id, name, null);
                    PersonFields.uniqueContact(people, id, contact, null);
                } else {
                    PersonFields.unique(people, id, existing.name(), existing.id());
                    for (String alias : existing.aliases())
                        if (people.treeNameTaken(id, alias))
                            throw new InvalidSheetException(
                                    "The alias " + alias + " is already in use on a sheet of this sheet's tree.");
                    PersonFields.uniqueContact(people, id, contact, existing.id());
                }
                if (existing == null || !grade.equals(existing.grade())) grades.requireChoosable(id, grade);
                if (!names.add(name.toLowerCase(Locale.ROOT)) || (existing != null && !matched.add(existing.id())))
                    throw new InvalidSheetException("The name " + name + " is given twice in the import.");
                if (contact != null && !contacts.add(contact))
                    throw new InvalidSheetException("The contact " + contact + " is given twice in the import.");
                lines.add(new Line(name, grade, terms, contact, existing));
            } catch (InvalidSheetException e) {
                throw new InvalidSheetException("Line " + (i + 1) + ": " + e.getMessage());
            }
        }
        if (lines.isEmpty()) throw new InvalidSheetException("Paste at least one line of name,grade,terms,contact.");

        LocalDate today = sheets.today(id);
        int added = 0;
        int updated = 0;
        for (Line line : lines) {
            Rollup.Snapshot figuresBefore = rollup.snapshot(id);
            PersonResponse before = line.existing();
            if (before != null) {
                Integer terms = line.terms() != null ? line.terms() : before.terms();
                String contact = line.contact() != null ? line.contact() : before.contact();
                if (!people.update(id, before.id(), before.version(), before.name(), contact))
                    throw new InvalidSheetException("Someone else has changed " + before.name() + "; import again.");
                if (line.terms() != null) people.recordTerms(id, before.id(), null, line.terms());
                if (!line.grade().equals(before.grade())) people.recordGrade(id, before.id(), today, line.grade());
                PersonResponse saved = people.find(id, before.id());
                String gradeToday = saved != null ? saved.grade() : line.grade();
                audit.record("PERSON_EDITED sheet=" + id + " by=" + by + " name=" + before.name() + " grade=" + gradeToday
                        + (Objects.equals(terms, before.terms()) ? "" : " terms=" + (terms == null ? "" : terms))
                        + (Objects.equals(contact, before.contact()) ? "" : " contact=" + (contact == null ? "" : contact)));
                rollup.report(id, by, figuresBefore);
                updated++;
                continue;
            }
            added++;
            people.add(id, line.name(), line.grade(), line.terms(), line.contact());
            audit.record("PERSON_ADDED sheet=" + id + " by=" + by + " name=" + line.name() + " grade=" + line.grade()
                    + (line.terms() == null ? "" : " terms=" + line.terms())
                    + (line.contact() == null ? "" : " contact=" + line.contact()));
            rollup.report(id, by, figuresBefore);
        }
        response.send(new ImportResponse(added, updated));
    }
}
