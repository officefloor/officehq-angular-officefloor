package net.officefloor.hq.app.person;

import net.officefloor.hq.app.settings.Role;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/people/{personId}/retire: retire the person from a date (the sheet's
 *  today when blank) and return them. */
public class RetirePerson {
    public void retire(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody RetireRequest request, SheetStore sheets, PersonStore store, Audit audit,
            SettingsStore roles, Rollup rollup, ObjectResponse<Person> response) throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String raw = request == null || request.date() == null ? "" : request.date().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (roles.viewer(sheet, user)) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPersonException("Load the sheet first.");
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        LocalDate from;
        if (raw.isEmpty()) {
            from = today;
        } else {
            try {
                from = LocalDate.parse(raw);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("Enter a date as yyyy-mm-dd.");
            }
        }
        // Retiring moves figures once the sheet's today reaches the date, like any other change.
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Person saved = store.retire(sheet, id, from);
        if (saved == null) throw new InvalidPersonException("No such person on this sheet.");
        audit.change("PERSON_RETIRED", sheet, user, "name=" + saved.name(), "from=" + saved.retiredFrom());
        rollup.audit(sheet, user, before);
        response.send(saved);
    }
}
