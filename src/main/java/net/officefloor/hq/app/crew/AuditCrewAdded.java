package net.officefloor.hq.app.crew;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the added crew in the audit file (once it is written). */
public class AuditCrewAdded {

    public void audit(@Val AddedCrew crew, @Val Sheet sheet, HttpServletRequest http, Audit audit) {
        audit.change("CREW_ADDED", sheet.getId(), Audit.user(http), "name=" + crew.name(), "lead=" + crew.lead());
    }
}
