package net.officefloor.hq.app.pool;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the added pool in the audit file (once it is written). */
public class AuditPoolAdded {

    public void audit(@Val NewPool pool, @Val Sheet sheet, HttpServletRequest http, Audit audit) {
        audit.change("POOL_ADDED", sheet.getId(), Audit.user(http), "name=" + pool.name());
    }
}
