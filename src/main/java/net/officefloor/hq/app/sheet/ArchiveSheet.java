package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Archive the sheet: from now on everything on it stays visible and every change is refused. */
public class ArchiveSheet {
    public void archive(@PathVariable("sheetId") String sheetId, @Val SheetArchiveRequest request,
            SheetRepository repository, Audit audit, Out<SheetResponse> sheet) throws SheetNotFoundException {
        String id = sheetId.trim();
        if (!repository.archive(id)) {
            throw new SheetNotFoundException(id);
        }
        audit.change("SHEET_ARCHIVED", id, request.user().trim());
        String today = repository.today(id).orElseThrow(() -> new SheetNotFoundException(id)).toString();
        sheet.set(new SheetResponse(id, today, true, repository.lastBatch(id)));
    }
}
