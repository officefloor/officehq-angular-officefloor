package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Val;

/** Records the transfer in the audit file of both sheets, each followed by the figures it moved there, once every rule has let it through. */
public class RecordPersonTransferred {
    public void record(@Val ValidTransfer request, @Val Transferred transferred, Audit audit, Rollup rollup) {
        audit.record("PERSON_TRANSFERRED sheet=" + request.sheetId() + " by=" + request.user() + " name="
                + transferred.name() + " to=" + request.toSheetId());
        rollup.record(request.sheetId(), request.user(),
                transferred.departed() == null ? List.of() : List.of(transferred.departed()));
        audit.record("PERSON_TRANSFERRED sheet=" + request.toSheetId() + " by=" + request.user() + " name="
                + transferred.name() + " from=" + request.sheetId());
        rollup.record(request.toSheetId(), request.user());
    }
}
