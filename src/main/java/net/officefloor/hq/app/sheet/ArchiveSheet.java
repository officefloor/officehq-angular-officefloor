package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Archives the sheet. Only a steward may, and a sheet archived already is refused; a refusal changes
 * nothing. From then on everything on the sheet stays visible and every change to it is refused.
 */
public class ArchiveSheet {
    public void archive(@PathVariable("sheetId") String sheetId, @RequestBody ArchiveRequest request,
            SheetRepository repository, SettingRepository settings, Audit audit, Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidSheetException("Sign in first");
        }
        if (id.isEmpty() || !settings.sheetExists(id)) {
            throw new InvalidSheetException("Load the sheet first");
        }
        ViewerGuard.refuse(settings, id, by, InvalidSheetException::new);
        if (!SettingRepository.STEWARD.equals(settings.roleOf(id, by))) {
            throw new InvalidSheetException("Only a steward can archive the sheet.");
        }
        if (!repository.archive(id)) {
            throw new InvalidSheetException(ViewerGuard.ARCHIVED);
        }
        audit.record("SHEET_ARCHIVED sheet=" + id + " by=" + by);
        sheet.set(new SheetResponse(id, repository.today(id).toString(), true));
    }
}
