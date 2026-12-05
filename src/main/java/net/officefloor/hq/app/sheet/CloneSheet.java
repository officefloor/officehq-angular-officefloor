package net.officefloor.hq.app.sheet;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/**
 * A steward clones the sheet to another id, which must never have been used (see {@link SheetCloneRepository}).
 * Refused, writing nothing, for anyone but a steward or an id already used (this sheet's own included).
 */
public class CloneSheet {
    public SheetCloned clone(@Val ValidClone request, @Val Sheet sheet, HttpServletRequest http,
            SettingsRepository settings, SheetRepository sheets, SheetCloneRepository cloner)
            throws SheetCloneRefusedException {
        String user = AuditLine.user(http);
        if (!"steward".equals(settings.role(sheet.id(), user))) {
            throw new SheetCloneRefusedException("Only a steward can clone the sheet.");
        }
        String to = request.toSheetId();
        if (to.equals(sheet.id()) || sheets.exists(to)) {
            throw new SheetCloneRefusedException("Sheet " + to + " is already in use: clone to an empty sheet.");
        }
        cloner.copy(sheet.id(), to, user);
        return new SheetCloned(sheet.id(), to);
    }
}
