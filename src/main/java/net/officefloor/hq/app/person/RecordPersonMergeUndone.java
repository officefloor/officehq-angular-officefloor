package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Val;

/** Records the undone merge in the audit file, then the figures it moved, once every rule has let it through. */
public class RecordPersonMergeUndone {
    public void record(@Val ValidMergeUndo request, @Val MergeUndone undone, Audit audit, Rollup rollup) {
        audit.record("PERSON_MERGE_UNDONE sheet=" + request.sheetId() + " by=" + request.user() + " name=" + undone.name()
                + " from=" + undone.from());
        rollup.record(request.sheetId(), request.user());
    }
}
