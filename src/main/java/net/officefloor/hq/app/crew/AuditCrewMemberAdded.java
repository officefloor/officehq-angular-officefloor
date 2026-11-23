package net.officefloor.hq.app.crew;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the added crew member in the audit file (once it is written). */
public class AuditCrewMemberAdded {

    public void audit(@Val AddedCrewMember member, @Val Sheet sheet, HttpServletRequest http, Audit audit) {
        audit.change("CREW_MEMBER_ADDED", sheet.getId(), Audit.user(http), "crew=" + member.crew(),
                "name=" + member.name());
    }
}
