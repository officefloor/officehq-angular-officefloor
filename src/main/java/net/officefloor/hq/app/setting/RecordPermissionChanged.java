package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the permission entry just saved (SETTING_CHANGED key=perm-<action> value=<roles>, blank for the standing rule). */
public class RecordPermissionChanged {
    public void record(@Val Permission permission, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                "key=perm-" + permission.action(), "value=" + permission.roles()));
    }
}
