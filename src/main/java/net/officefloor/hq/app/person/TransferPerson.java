package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/people/{personId}/transfer: a steward moves a person (not retired) to
 *  another sheet by id, with their grades, terms, contact, aliases and claims; gets back the person as
 *  they now stand on the other sheet. When someone there already has the person's name or one of
 *  their aliases (as names are compared), the person is merged into them on arrival, as a merge does. */
public class TransferPerson {
    public void transfer(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody TransferRequest request, SheetStore sheets, PersonStore store, ClaimStore claims,
            PeriodStore periods, Audit audit, SettingsStore roles, Rollup rollup, ObjectResponse<Person> response)
            throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String to = request == null || request.to() == null ? "" : request.to().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (roles.viewer(sheet, user)) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        if (!Role.STEWARD.equals(roles.role(sheet, user)))
            throw new InvalidPersonException("Only a steward can transfer people.");
        if (sheets.today(sheet) == null) throw new InvalidPersonException("Load the sheet first.");
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        Person person = store.find(sheet, id);
        if (person == null) throw new InvalidPersonException("No such person on this sheet.");
        if (person.retiredFrom() != null) throw new InvalidPersonException("A retired person cannot be transferred.");
        if (to.isEmpty()) throw new InvalidPersonException("Enter the id of the sheet to transfer to.");
        Transfer.Result moved = Transfer.move(sheet, person, to, user, sheets, store, claims, periods, audit, roles, rollup);
        response.send(store.find(to, moved.id()));
    }
}
