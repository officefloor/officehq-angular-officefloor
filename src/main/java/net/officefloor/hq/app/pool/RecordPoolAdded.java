package net.officefloor.hq.app.pool;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the pool just added (POOL_ADDED). */
public class RecordPoolAdded {
    public ValidPool record(@Parameter ValidPool pool, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("POOL_ADDED", sheet.id(), AuditLine.user(request), "name=" + pool.name()));
        return pool;
    }
}
