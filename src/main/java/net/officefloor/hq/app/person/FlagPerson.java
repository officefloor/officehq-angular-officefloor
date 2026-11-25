package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/people/{personId}/flag: a steward flags the person with a reason until a
 *  date (inclusive), replacing any flag they had, and returns them. While the sheet's today is on or
 *  before that date only a steward may open a claim of theirs. Anyone else, or a blank reason, is refused. */
public class FlagPerson {
    public void flag(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody FlagRequest request, PersonStore store, Audit audit, SettingsStore roles,
            ObjectResponse<Person> response) throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String reason = request == null || request.reason() == null ? "" : request.reason().trim();
        String rawUntil = request == null || request.until() == null ? "" : request.until().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        if (!Role.STEWARD.equals(roles.role(sheet, user)))
            throw new InvalidPersonException("Only a steward can flag a person.");
        if (reason.isEmpty()) throw new InvalidPersonException("Give a reason for the flag.");
        if (rawUntil.isEmpty()) throw new InvalidPersonException("Enter the date the flag lasts until.");
        LocalDate until;
        try {
            until = LocalDate.parse(rawUntil);
        } catch (DateTimeParseException e) {
            throw new InvalidPersonException("Enter a date as yyyy-mm-dd.");
        }
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        Person saved = store.flag(sheet, id, reason, until);
        if (saved == null) throw new InvalidPersonException("No such person on this sheet.");
        audit.change("PERSON_FLAGGED", sheet, user, "name=" + saved.name(), "reason=" + reason, "until=" + until);
        response.send(saved);
    }
}
