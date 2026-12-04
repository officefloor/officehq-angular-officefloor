package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the role just assigned (ROLE_SET). */
public class RecordRoleSet {
    public void record(@Parameter RoleResponse role, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("ROLE_SET", sheet.id(), AuditLine.user(request),
                "user=" + role.user(), "role=" + role.role()));
    }
}
