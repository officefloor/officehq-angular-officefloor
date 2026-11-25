package net.officefloor.hq.app.person;

import java.time.LocalDate;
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

/** POST /api/sheets/{sheetId}/people/{personId}/transfer-undo: on the sheet a transfer brought the
 *  person to, a steward undoes it on the same sheet-today they arrived: the person is transferred back
 *  to the sheet they came from, by the transfer rules, and this sheet writes PERSON_TRANSFER_UNDONE. */
public class UndoTransfer {
    public void undo(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody TransferRequest request, SheetStore sheets, PersonStore store, ClaimStore claims,
            PeriodStore periods, Audit audit, SettingsStore roles, Rollup rollup, ObjectResponse<Person> response)
            throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (roles.viewer(sheet, user)) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        if (!Role.STEWARD.equals(roles.role(sheet, user)))
            throw new InvalidPersonException("Only a steward can undo a transfer.");
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPersonException("Load the sheet first.");
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        Person person = store.find(sheet, id);
        if (person == null) throw new InvalidPersonException("No such person on this sheet.");
        LocalDate arrived = store.arrivedOn(sheet, id);
        if (person.origin() == null || person.origin().isBlank() || arrived == null)
            throw new InvalidPersonException("This person did not arrive by transfer.");
        if (!arrived.equals(today))
            throw new InvalidPersonException("A transfer can be undone only on the day the person arrived.");
        String to = person.origin();
        Transfer.Result moved = Transfer.move(sheet, person, to, user, sheets, store, claims, periods, audit, roles, rollup);
        audit.change("PERSON_TRANSFER_UNDONE", sheet, user, "name=" + person.name(), "to=" + to);
        rollup.audit(sheet, user, moved.beforeHere());
        response.send(store.find(to, moved.id()));
    }
}
