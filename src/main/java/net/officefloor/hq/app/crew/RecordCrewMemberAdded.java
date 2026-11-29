package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the added crew member in the audit file, once every rule has let it through. */
public class RecordCrewMemberAdded {
    public void record(@Val ValidCrewMember member, Audit audit) {
        audit.record("CREW_MEMBER_ADDED sheet=" + member.sheetId() + " by=" + member.user() + " crew="
                + member.crewName() + " name=" + member.personName());
    }
}
