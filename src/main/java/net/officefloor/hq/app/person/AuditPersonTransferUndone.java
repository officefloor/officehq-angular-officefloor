package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record on this sheet that the transfer that brought the person here was undone. */
public class AuditPersonTransferUndone {

    public void audit(@Val Transfer transfer, @Val Sheet sheet, Audit audit, HttpServletRequest http) {
        audit.change("PERSON_TRANSFER_UNDONE", sheet.getId(), Audit.user(http), "name=" + transfer.name(),
                "to=" + transfer.to().getId());
    }
}
