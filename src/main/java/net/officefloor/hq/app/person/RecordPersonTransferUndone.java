package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/**
 * Audits an undone transfer: the transfer back exactly as a transfer audits it (on both sheets), then this sheet
 * PERSON_TRANSFER_UNDONE name= to= followed by its rollup lines; the person as they now are on the sheet they went
 * back to goes on.
 */
public class RecordPersonTransferUndone {
    public Person record(@Parameter PersonTransferred transferred, @Val Figures before, HttpServletRequest request,
            Audit audit, Rollup rollup) {
        Person to = new RecordPersonTransferred().record(transferred, before, request, audit, rollup);
        String user = AuditLine.user(request);
        Person from = transferred.from();
        audit.record(AuditLine.of("PERSON_TRANSFER_UNDONE", from.sheetId(), user, "name=" + from.name(),
                "to=" + to.sheetId()));
        rollup.record(from.sheetId(), user, before, true);
        return to;
    }
}
