package net.officefloor.hq.app.person;

import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a request to transfer a person from a sheet that exists to another sheet. */
public class ValidateTransfer {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody TransferRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<TransferChange> out) throws InvalidPersonException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidPersonException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidPersonException("Sign in first");
        }
        if (settings.isViewer(id, request.user())) {
            throw new InvalidPersonException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(id)) {
            throw new InvalidPersonException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String to = request.toSheetId() == null ? "" : request.toSheetId().trim();
        if (to.isEmpty()) {
            throw new InvalidPersonException("Enter the id of the sheet to transfer to");
        }
        if (to.length() > 200) {
            throw new InvalidPersonException("That sheet id is too long");
        }
        out.set(new TransferChange(id, request.user().trim(), to));
    }
}
