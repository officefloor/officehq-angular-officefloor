package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Store the crew and record it. */
public class SaveCrew {
    public void save(@Val CrewChange change, CrewRepository crews, Audit audit) {
        crews.add(change.sheetId(), change.name(), change.leadId());
        audit.record("CREW_ADDED sheet=" + change.sheetId() + " by=" + change.user() + " name=" + change.name()
                + " lead=" + change.leadName());
    }
}
