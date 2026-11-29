package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the added crew in the audit file, once every rule has let it through. */
public class RecordCrewAdded {
    public void record(@Val ValidCrew crew, Audit audit) {
        audit.record("CREW_ADDED sheet=" + crew.sheetId() + " by=" + crew.user() + " name=" + crew.name() + " lead="
                + crew.leadName());
    }
}
