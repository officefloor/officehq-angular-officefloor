package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Undo the transfer that brought a person to this sheet (a steward only, on the sheet's today they arrived; a person
 * who did not arrive by transfer is refused): the person is transferred back to the sheet they came from by exactly
 * the transfer's rules and lines, then this sheet writes PERSON_TRANSFER_UNDONE and its rollup lines since before
 * the undo.
 */
public class UndoTransfer {
    public void undo(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val TransferUndoRequest request, SheetRepository sheets, PersonRepository people,
            SettingsRepository settings, PersonTransfers transfers, Audit audit, Rollup rollup,
            Out<TransferResponse> transferred)
            throws SheetNotFoundException, PersonNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        String user = request.user();
        if (!SettingsRepository.STEWARD.equals(settings.roleOf(id, user))) {
            throw new InvalidPersonException("Only a steward can undo a transfer.");
        }
        PersonResponse person = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        LocalDate arrived = people.arrivedOn(id, pid).orElse(null);
        if (person.originSheet() == null || arrived == null) {
            throw new InvalidPersonException(person.name() + " did not arrive by transfer.");
        }
        if (!arrived.equals(today)) {
            throw new InvalidPersonException("A transfer can be undone only on the day " + person.name() + " arrived.");
        }
        Rollup.Snapshot before = rollup.take(id);
        TransferResponse back = transfers.transfer(id, personId, user, person.originSheet());
        audit.change("PERSON_TRANSFER_UNDONE", id, user, "name=" + person.name(), "to=" + person.originSheet());
        rollup.record(id, user, before);
        transferred.set(back);
    }
}
