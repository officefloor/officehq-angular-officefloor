package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the rounding mode just saved (SETTING_CHANGED key=rounding); the sheet goes on to audit the figures it moved. */
public class RecordRoundingChanged {
    public Sheet record(@Val Rounding rounding, @Val Sheet sheet, @Val SettingFrom from, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                from.after("key=rounding", "value=" + SettingsRepository.roundingText(rounding.mode()))));
        return sheet;
    }
}
