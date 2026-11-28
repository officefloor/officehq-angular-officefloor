package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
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
 * writes nothing. Otherwise each person is added in order exactly as the person form would add them.
 */
public class ImportPeople {

    private record Line(String name, String grade, Integer terms, String contact) {
    }

    public void importPeople(@PathVariable("sheetId") String sheetId, @RequestBody ImportRequest request,
            SheetRepository sheets, PersonRepository people, Audit audit, Rollup rollup, SettingRepository settings,
            ObjectResponse<ImportResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        String text = request == null || request.text() == null ? "" : request.text();

        List<Line> lines = new ArrayList<>();
        Set<String> names = new HashSet<>();
        Set<String> contacts = new HashSet<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) continue;
            try {
                String[] f = raw[i].split(",", -1);
                if (f.length < 2 || f.length > 4)
                    throw new InvalidSheetException("Write the line as name,grade,terms,contact.");
                PersonRequest fields = new PersonRequest(by, f[0], f[1], null, null, f.length > 2 ? f[2] : null,
                        f.length > 3 ? f[3] : null);
                String name = PersonFields.name(fields);
                String grade = PersonFields.grade(fields);
                Integer terms = PersonFields.terms(fields);
                String contact = PersonFields.contact(fields);
                PersonFields.unique(people, id, name, null);
                PersonFields.uniqueContact(people, id, contact, null);
                if (!names.add(name.toLowerCase(Locale.ROOT)))
                    throw new InvalidSheetException("The name " + name + " is given twice in the import.");
                if (contact != null && !contacts.add(contact))
                    throw new InvalidSheetException("The contact " + contact + " is given twice in the import.");
                lines.add(new Line(name, grade, terms, contact));
            } catch (InvalidSheetException e) {
                throw new InvalidSheetException("Line " + (i + 1) + ": " + e.getMessage());
            }
        }
        if (lines.isEmpty()) throw new InvalidSheetException("Paste at least one line of name,grade,terms,contact.");

        for (Line line : lines) {
            Rollup.Snapshot figuresBefore = rollup.snapshot(id);
            people.add(id, line.name(), line.grade(), line.terms(), line.contact());
            audit.record("PERSON_ADDED sheet=" + id + " by=" + by + " name=" + line.name() + " grade=" + line.grade()
                    + (line.terms() == null ? "" : " terms=" + line.terms())
                    + (line.contact() == null ? "" : " contact=" + line.contact()));
            rollup.report(id, by, figuresBefore);
        }
        response.send(new ImportResponse(lines.size()));
    }
}
