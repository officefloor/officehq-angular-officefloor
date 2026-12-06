package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Refuses a change to the sheet's today by a user whose role the permission matrix does not allow to change it
 * (blank: the standing rule, anyone but a viewer).
 */
public class TodayPermissionGuard {

    public void guard(@PathVariable("sheetId") String sheetId, HttpServletRequest request,
            SettingsRepository settings) throws ViewerRefusedException {
        if (!settings.allowed(sheetId.trim(), AuditLine.user(request), "today")) {
            throw new ViewerRefusedException("Your role may not change the sheet's today.");
        }
    }

}
