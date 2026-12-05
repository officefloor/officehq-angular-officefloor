package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the delegation just made (DELEGATED user=<user> from=<date> to=<date>). */
public class RecordDelegated {
    public void record(@Parameter DelegationResponse delegation, @Val Sheet sheet, HttpServletRequest request,
            Audit audit) {
        audit.record(AuditLine.of("DELEGATED", sheet.id(), AuditLine.user(request),
                "user=" + delegation.user(), "from=" + delegation.from(), "to=" + delegation.to()));
    }
}
