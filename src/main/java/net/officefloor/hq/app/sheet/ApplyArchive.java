package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Archives the sheet when the signed-in user acts as a steward on it; audits SHEET_ARCHIVED and publishes the sheet. */
public class ApplyArchive {
    public void apply(@PathVariable("sheetId") String sheetId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, ArchiveRefusedException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        if (!"steward".equals(repository.role(id, user == null ? "" : user.trim()))) {
            throw new ArchiveRefusedException();
        }
        repository.archive(id);
        audit.sheetArchived(id, user);
        sheet.set(repository.find(id));
    }
}
