package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Val;

/** Records the merge in the audit file, then the figures it moved, once every rule has let it through. */
public class RecordPersonMerged {
    public void record(@Val ValidMerge request, @Val Merged merged, Audit audit, Rollup rollup) {
        audit.record("PERSON_MERGED sheet=" + request.sheetId() + " by=" + request.user() + " from=" + merged.from()
                + " into=" + merged.into());
        rollup.record(request.sheetId(), request.user(),
                merged.departed() == null ? List.of() : List.of(merged.departed()));
    }
}
