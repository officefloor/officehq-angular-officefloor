package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits a grade's proof threshold just saved (SETTING_CHANGED key=proof-threshold-<grade>, value blank for none). */
public class RecordGradeProofThresholdChanged {
    public void record(@Val GradeProofThreshold threshold, @Val Sheet sheet, @Val SettingFrom from,
            HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                from.after("key=proof-threshold-" + threshold.grade(), "value=" + SettingsRepository.money(threshold.cents()))));
    }
}
