package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** A steward archives the sheet: from then on every change is refused. A refused archive writes nothing. */
public class ArchiveSheet {
    public void archive(@PathVariable("sheetId") String sheetId, @RequestBody LoadSheetRequest request,
            SheetRepository repository, SettingRepository settings, Audit audit,
            ObjectResponse<SheetResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        if (repository.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        if (repository.archived(id)) throw new InvalidSheetException("The sheet is archived.");
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward can archive the sheet.");
        repository.archive(id);
        audit.record("SHEET_ARCHIVED sheet=" + id + " by=" + by);
        response.send(new SheetResponse(id, repository.today(id).toString(), true));
    }
}
