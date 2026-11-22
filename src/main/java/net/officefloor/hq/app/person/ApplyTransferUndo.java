package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * On the sheet a transfer brought a person to, a steward undoes it on the sheet's today they arrived: the person is
 * transferred back to the sheet they came from by exactly the transfer rules and lines, then this sheet writes
 * PERSON_TRANSFER_UNDONE (and its figures as moved since before the undo). Refused for anyone but a steward, a person
 * who did not arrive by transfer, any later (or earlier) day, and whatever a transfer refuses.
 */
public class ApplyTransferUndo {
    public void apply(@PathVariable("personId") String personId, @Val TransferUndoChange change, PersonRepository people,
            SettingsRepository settings, SheetRepository sheets, PersonTransfers transfers, Audit audit, Rollup rollup,
            Out<Person> personOut) throws PersonNotFoundException, InvalidPersonException {
        String sheetId = change.sheetId();
        long id = parse(personId);
        if (id < 0) throw new PersonNotFoundException(personId);
        Person person = people.find(sheetId, id).orElseThrow(() -> new PersonNotFoundException(personId));
        if (settings.roleOf(sheetId, change.user()) != Role.STEWARD) {
            throw new InvalidPersonException("Only a steward may undo a transfer");
        }
        String origin = person.origin() == null ? "" : person.origin().trim();
        LocalDate arrived = people.arrivedOn(sheetId, id).orElse(null);
        if (origin.isEmpty() || arrived == null) {
            throw new InvalidPersonException(person.name() + " did not arrive by transfer");
        }
        LocalDate today = sheets.find(sheetId).orElseThrow().today();
        if (!arrived.equals(today)) {
            throw new InvalidPersonException("A transfer can be undone only on the day the person arrived (" + arrived + ")");
        }
        Rollup.Snapshot before = rollup.snapshot(sheetId);
        Person back = transfers.transfer(sheetId, change.user(), person, origin);
        audit.record("PERSON_TRANSFER_UNDONE sheet=" + sheetId + " by=" + change.user() + " name=" + person.name()
                + " to=" + origin);
        rollup.record(sheetId, change.user(), before);
        personOut.set(back);
    }

    private static long parse(String raw) {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
