package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the alert threshold just saved (SETTING_CHANGED key=alert-threshold value=<amount>, blank when off). */
public class RecordAlertThresholdChanged {
    public void record(@Val AlertThreshold threshold, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                "key=alert-threshold", "value=" + SettingsRepository.money(threshold.cents())));
    }
}
