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

/** PUT /api/sheets/{sheetId}/people/{personId}/hold: add a hold on the person from a from-date (the
 *  sheet's today when blank) to an optional to-date, and return them. */
public class HoldPerson {
    public void hold(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody HoldRequest request, SheetStore sheets, PersonStore store, Audit audit, Rollup rollup,
            SettingsStore roles, ObjectResponse<Person> response) throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String rawFrom = request == null || request.from() == null ? "" : request.from().trim();
        String rawTo = request == null || request.to() == null ? "" : request.to().trim();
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
        LocalDate to;
        try {
            from = rawFrom.isEmpty() ? today : LocalDate.parse(rawFrom);
            to = rawTo.isEmpty() ? null : LocalDate.parse(rawTo);
        } catch (DateTimeParseException e) {
            throw new InvalidPersonException("Enter a date as yyyy-mm-dd.");
        }
        if (to != null && to.isBefore(from))
            throw new InvalidPersonException("The to-date cannot be before the from-date.");
        Person current = store.find(sheet, id);
        if (current == null) throw new InvalidPersonException("No such person on this sheet.");
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Person saved = store.addHold(sheet, id, from, to, user);
        if (saved == null) throw new InvalidPersonException("No such person on this sheet.");
        audit.change("PERSON_HELD", sheet, user, "name=" + saved.name(), "from=" + from);
        rollup.audit(sheet, user, before);
        response.send(saved);
    }
}
