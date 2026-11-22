package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a void reason for a sheet that exists: non-blank text (trimmed) not already on its list. */
public class ValidateVoidReason {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody VoidReasonRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<VoidReasonChange> out) throws InvalidSettingException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidSettingException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidSettingException("Sign in first");
        }
        String user = request.user().trim();
        if (settings.isArchived(id)) {
            throw new InvalidSettingException(SettingsRepository.ARCHIVED_REFUSED);
        }
        if (settings.isViewer(id, user)) {
            throw new InvalidSettingException(SettingsRepository.VIEWER_REFUSED);
        }
        String reason = request.reason() == null ? "" : request.reason().trim();
        if (reason.isEmpty()) {
            throw new InvalidSettingException("Type a void reason");
        }
        if (reason.length() > 250) {
            throw new InvalidSettingException("A void reason is at most 250 characters");
        }
        if (settings.voidReasons(id).contains(reason)) {
            throw new InvalidSettingException("\"" + reason + "\" is already a void reason");
        }
        out.set(new VoidReasonChange(id, user, reason));
    }
}
