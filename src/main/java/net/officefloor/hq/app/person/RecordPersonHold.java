package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Val;

/**
 * Records the hold (PERSON_HELD) or release (PERSON_RELEASED) in the audit file, then the figures it
 * moved, once every rule has let it through.
 */
public class RecordPersonHold {
    public void record(@Val ValidHold request, @Val PersonResponse person, Audit audit, Rollup rollup) {
        audit.record((person.held() ? "PERSON_HELD" : "PERSON_RELEASED") + " sheet=" + request.sheetId() + " by="
                + request.user() + " name=" + person.name());
        rollup.record(request.sheetId(), request.user());
    }
}
