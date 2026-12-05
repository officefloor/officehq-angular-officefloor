package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the review threshold just saved (SETTING_CHANGED key=review-threshold, value blank for none). */
public class RecordReviewThresholdChanged {
    public void record(@Val ReviewThreshold threshold, @Val Sheet sheet, @Val SettingFrom from, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                from.after("key=review-threshold", "value=" + SettingsRepository.money(threshold.cents()))));
    }
}
