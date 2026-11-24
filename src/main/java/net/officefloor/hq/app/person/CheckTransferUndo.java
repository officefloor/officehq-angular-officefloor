package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Check a transfer may be undone: only a steward of this sheet, only for a person who arrived here by
 *  transfer, and only on the sheet's today they arrived. Publishes the transfer back to the sheet they
 *  came from, done by the transfer's own rules. */
public class CheckTransferUndo {

    public void check(@Val Person person, @Val Sheet sheet, SheetRoleRepository roles, HttpServletRequest http,
            Out<TransferInput> inputOut) throws InvalidPersonException {
        if (!SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), Audit.user(http)))) {
            throw new InvalidPersonException("Only a steward may undo a transfer.");
        }
        if (person.getOrigin() == null || person.getArrivedOn() == null) {
            throw new InvalidPersonException(person.getName() + " did not arrive on this sheet by transfer.");
        }
        if (!person.getArrivedOn().equals(sheet.getToday())) {
            throw new InvalidPersonException("A transfer can be undone only on the day the person arrived ("
                    + person.getArrivedOn() + ").");
        }
        inputOut.set(new TransferInput(person.getOrigin()));
    }
}
