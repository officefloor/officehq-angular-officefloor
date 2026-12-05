package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Audits a grade's grace days just saved (SETTING_CHANGED key=grace-<grade> value=<days>; value blank when
 * cleared); the sheet goes on to audit the figures it moved.
 */
public class RecordGradeGraceChanged {
    public Sheet record(@Val GradeGrace grace, @Val Sheet sheet, @Val SettingFrom from, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                from.after("key=grace-" + grace.grade(), "value=" + (grace.days() == null ? "" : grace.days()))));
        return sheet;
    }
}
