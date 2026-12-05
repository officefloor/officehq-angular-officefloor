package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits a grade's clerk limit just saved (SETTING_CHANGED key=clerk-limit-<grade>, value blank for none). */
public class RecordGradeClerkLimitChanged {
    public void record(@Val GradeClerkLimit limit, @Val Sheet sheet, @Val SettingFrom from,
            HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                from.after("key=clerk-limit-" + limit.grade(), "value=" + SettingsRepository.money(limit.cents()))));
    }
}
