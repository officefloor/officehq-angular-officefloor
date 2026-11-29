package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Val;

/**
 * Records, after the transfer back has been recorded, that this sheet undid the transfer, followed by the
 * figures the undo moved off this sheet.
 */
public class RecordPersonTransferUndone {
    public void record(@Val ValidTransfer request, @Val Transferred transferred, Audit audit, Rollup rollup) {
        audit.record("PERSON_TRANSFER_UNDONE sheet=" + request.sheetId() + " by=" + request.user() + " name="
                + transferred.name() + " to=" + request.toSheetId());
        rollup.record(request.sheetId(), request.user(),
                transferred.departed() == null ? List.of() : List.of(transferred.departed()));
    }
}
