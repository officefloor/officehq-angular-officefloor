package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the clerk limit just saved (SETTING_CHANGED key=clerk-limit, value blank for no limit). */
public class RecordClerkLimitChanged {
    public void record(@Val ClerkLimit limit, @Val Sheet sheet, @Val SettingFrom from, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                from.after("key=clerk-limit", "value=" + SettingsRepository.money(limit.cents()))));
    }
}
