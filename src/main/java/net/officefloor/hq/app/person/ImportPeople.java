package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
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
 * may be absent or blank; blank lines are skipped) each add a person, in order, as the person form
 * would. Every line is checked first with the form's rules, and a name or contact repeated within
 * the paste is refused; one failing line refuses the whole import and nothing is written. Responds
 * with the added people, in the order added.
 */
public class ImportPeople {

    public void create(@PathVariable("sheetId") String sheetId, @RequestBody ImportRequest request,
            SheetStore sheets, PersonStore store, Audit audit, Rollup rollup, SettingsStore roles,
            ObjectResponse<List<Person>> response) throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String text = request == null || request.text() == null ? "" : request.text();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (sheets.today(sheet) == null) throw new InvalidPersonException("Load the sheet first.");
        if (roles.viewer(sheet, user)) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);

        List<PersonInput> lines = new ArrayList<>();
        Set<String> names = new HashSet<>();
        Set<String> contacts = new HashSet<>();
        String[] raw = text.split("\\r?\\n|\\r");
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) continue;
            String[] f = raw[i].split(",", -1);
            try {
                if (f.length > 4) throw new InvalidPersonException("Give at most name,grade,terms,contact.");
                PersonInput in = PersonInput.of(new PersonRequest(f[0], f.length > 1 ? f[1] : "", user, null, null,
                        f.length > 2 ? f[2] : "", f.length > 3 ? f[3] : ""));
                store.checkAdd(sheet, in);
                if (!names.add(in.name().toLowerCase(Locale.ROOT)))
                    throw new InvalidPersonException("The name " + in.name() + " is repeated in the paste.");
                if (in.contact() != null && !contacts.add(in.contact()))
                    throw new InvalidPersonException("The contact " + in.contact() + " is repeated in the paste.");
                lines.add(in);
            } catch (InvalidPersonException e) {
                throw new InvalidPersonException("Line " + (i + 1) + ": " + e.getMessage());
            }
        }
        if (lines.isEmpty()) throw new InvalidPersonException("Paste at least one line of name,grade,terms,contact.");

        List<Person> added = new ArrayList<>();
        for (PersonInput in : lines) {
            Rollup.Snapshot before = rollup.snapshot(sheet);
            Person saved = store.add(sheet, in);
            List<String> fields = new ArrayList<>(List.of("name=" + saved.name(), "grade=" + saved.grade()));
            if (saved.terms() != null) fields.add("terms=" + saved.terms());
            if (in.contact() != null) fields.add("contact=" + in.contact());
            audit.change("PERSON_ADDED", sheet, in.user(), fields.toArray(String[]::new));
            rollup.audit(sheet, in.user(), before);
            added.add(saved);
        }
        response.send(added);
    }
}
