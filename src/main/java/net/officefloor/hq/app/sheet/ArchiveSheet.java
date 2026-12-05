package net.officefloor.hq.app.sheet;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/** Archives the sheet when the user acts as a steward on it, auditing SHEET_ARCHIVED; anyone else is refused. */
public class ArchiveSheet {
    public Sheet archive(@Val Sheet sheet, HttpServletRequest request, SettingsRepository settings,
            SheetRepository repository, Audit audit) throws NotStewardException {
        String user = AuditLine.user(request);
        if (!"steward".equals(settings.role(sheet.id(), user))) {
            throw new NotStewardException("Only a steward can archive the sheet.");
        }
        repository.archive(sheet.id());
        audit.record(AuditLine.of("SHEET_ARCHIVED", sheet.id(), user));
        return new Sheet(sheet.id(), sheet.today(), true);
    }
}
