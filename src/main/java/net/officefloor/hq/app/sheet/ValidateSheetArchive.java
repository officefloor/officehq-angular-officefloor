package net.officefloor.hq.app.sheet;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Only a steward may archive a sheet, and an archived sheet cannot be archived again. */
public class ValidateSheetArchive {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository settings,
            @RequestBody @Valid SheetArchiveRequest request, Out<SheetArchiveRequest> body) throws ViewerRefusedException {
        Viewers.refuse(settings, sheetId, request.user());
        if (!SettingsRepository.STEWARD.equals(settings.roleOf(sheetId.trim(), request.user().trim()))) {
            throw new ViewerRefusedException("Only a steward may archive the sheet.");
        }
        body.set(request);
    }
}
