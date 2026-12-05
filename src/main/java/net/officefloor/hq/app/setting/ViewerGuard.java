package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.SheetArchivedException;
import net.officefloor.hq.app.sheet.SheetRepository;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Refuses any change to an archived sheet, and any change by a user the sheet makes a viewer: a viewer sees
 * everything and changes nothing.
 */
public class ViewerGuard {

    public void guard(@PathVariable("sheetId") String sheetId, HttpServletRequest request,
            SettingsRepository settings, SheetRepository sheets) throws ViewerRefusedException {
        String sheet = sheetId.trim();
        if (sheets.isArchived(sheet)) {
            throw new SheetArchivedException();
        }
        if (settings.isViewer(sheet, AuditLine.user(request))) {
            throw new ViewerRefusedException("A viewer cannot change anything on this sheet.");
        }
    }

}
