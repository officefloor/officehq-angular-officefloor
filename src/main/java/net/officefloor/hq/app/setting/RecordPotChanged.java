package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the pot just saved (SETTING_CHANGED key=pot value=<pot>, blank for none); the sheet goes on to audit the figures it moved. */
public class RecordPotChanged {
    public Sheet record(@Val Pot pot, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                "key=pot", "value=" + SettingsRepository.money(pot.cents())));
        return sheet;
    }
}
