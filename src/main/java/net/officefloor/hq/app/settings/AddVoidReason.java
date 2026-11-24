package net.officefloor.hq.app.settings;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/void-reasons: add a reason (trimmed) to the sheet's void reasons; a blank
 *  reason or one already on the list is refused. Writes VOID_REASON_ADDED; returns the sheet's reasons. */
public class AddVoidReason {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody VoidReasonRequest request,
            SheetStore sheets, SettingsStore settings, VoidReasonStore store, Audit audit,
            ObjectResponse<List<VoidReason>> response) throws InvalidSettingException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String reason = request == null || request.reason() == null ? "" : request.reason().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidSettingException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidSettingException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidSettingException(Role.ARCHIVED_REFUSED);
        if (sheets.today(sheet) == null) throw new InvalidSettingException("Load the sheet first.");
        if (reason.isEmpty()) throw new InvalidSettingException("Enter a void reason.");
        if (reason.length() > 200) throw new InvalidSettingException("A void reason is at most 200 characters.");
        if (!store.add(sheet, reason, user)) throw new InvalidSettingException(reason + " is already a void reason.");
        audit.change("VOID_REASON_ADDED", sheet, user, "reason=" + reason);
        response.send(store.list(sheet));
    }
}
