package net.officefloor.hq.app.crew;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Adds the crew and audits it (CREW_ADDED); refuses (writing nothing) a name the sheet already has. */
public class SaveCrew {
    public void save(@Val ValidCrew crew, @Val Sheet sheet, CrewRepository repository, HttpServletRequest request,
            Audit audit) throws InvalidCrewException {
        String lead = repository.add(sheet.id(), crew);
        audit.record(AuditLine.of("CREW_ADDED", sheet.id(), AuditLine.user(request), "name=" + crew.name(),
                "lead=" + lead));
    }
}
