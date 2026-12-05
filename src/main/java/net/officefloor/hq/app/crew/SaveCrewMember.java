package net.officefloor.hq.app.crew;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Adds the member to the crew and audits it (CREW_MEMBER_ADDED); refuses (writing nothing) the lead or a member. */
public class SaveCrewMember {
    public void save(@Val ValidCrewMember member, @Val Sheet sheet, CrewRepository repository,
            HttpServletRequest request, Audit audit) throws InvalidCrewException {
        String name = repository.addMember(sheet.id(), member);
        audit.record(AuditLine.of("CREW_MEMBER_ADDED", sheet.id(), AuditLine.user(request), "crew=" + member.crew(),
                "name=" + name));
    }
}
