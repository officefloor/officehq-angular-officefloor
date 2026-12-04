package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Split an import into its lines (blank lines skipped) and check each by the person form's rules; a
 * name or contact repeated within the import is refused too. Nothing is written here.
 */
public class ValidateImport {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ImportRequest request,
            net.officefloor.hq.app.settings.SettingsStore settings, net.officefloor.hq.app.grade.GradeStore grades,
            Out<ImportLines> lines) throws InvalidSheetRequestException {
        String sheet = net.officefloor.hq.app.sheet.SheetIds.check(sheetId);
        // a retired default grade falls back to A
        String defaultGrade = grades.defaultFor(sheet, settings.defaultGrade(sheet));
        String text = request == null || request.text() == null ? "" : request.text();
        String[] raw = text.split("\r?\n|\r", -1);
        List<PersonFields> checked = new ArrayList<>();
        Set<String> names = new HashSet<>();
        Set<String> contacts = new HashSet<>();
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            if (line.isBlank()) {
                continue;
            }
            int number = i + 1;
            String[] parts = line.split(",", -1);
            if (parts.length < 2 || parts.length > 4) {
                throw new InvalidSheetRequestException("Line " + number + ": enter name,grade,terms,contact.");
            }
            PersonFields fields;
            try {
                fields = PersonRules.check(new PersonRequest(parts[0], parts[1].isBlank() ? defaultGrade : parts[1], null, null,
                        parts.length > 2 ? parts[2] : "", parts.length > 3 ? parts[3] : ""));
            } catch (InvalidSheetRequestException e) {
                throw new InvalidSheetRequestException("Line " + number + ": " + e.getMessage());
            }
            if (!names.add(PersonStore.nameKey(fields.name()))) {
                throw new InvalidSheetRequestException("Line " + number + ": that name is already earlier in the import.");
            }
            if (fields.contact() != null && !contacts.add(fields.contact().toLowerCase(Locale.ROOT))) {
                throw new InvalidSheetRequestException("Line " + number + ": that contact is already earlier in the import.");
            }
            checked.add(fields);
        }
        if (checked.isEmpty()) {
            throw new InvalidSheetRequestException("Paste at least one line of name,grade,terms,contact.");
        }
        lines.set(new ImportLines(checked));
    }
}
