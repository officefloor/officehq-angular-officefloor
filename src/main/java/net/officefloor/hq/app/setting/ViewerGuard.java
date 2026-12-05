package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import org.springframework.web.bind.annotation.PathVariable;

/** Refuses any change by a user the sheet makes a viewer: a viewer sees everything and changes nothing. */
public class ViewerGuard {

    public void guard(@PathVariable("sheetId") String sheetId, HttpServletRequest request,
            SettingsRepository settings) throws ViewerRefusedException {
        if (settings.isViewer(sheetId.trim(), AuditLine.user(request))) {
            throw new ViewerRefusedException("A viewer cannot change anything on this sheet.");
        }
    }

}
