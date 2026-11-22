package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Store the crew member and record it. */
public class SaveCrewMember {
    public void save(@Val CrewMemberChange change, CrewRepository crews, Audit audit) {
        crews.addMember(change.sheetId(), change.crew(), change.personId());
        audit.record("CREW_MEMBER_ADDED sheet=" + change.sheetId() + " by=" + change.user() + " crew=" + change.crew()
                + " name=" + change.personName());
    }
}
