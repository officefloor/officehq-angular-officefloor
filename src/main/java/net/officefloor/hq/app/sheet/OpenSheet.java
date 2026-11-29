package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Opens the sheet by id, creating it (empty) if it was never loaded before. */
public class OpenSheet {
    public void open(@PathVariable("sheetId") String sheetId, @RequestBody OpenSheetRequest request,
            SheetRepository repository, Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (id.isEmpty() || id.length() > 200) {
            throw new InvalidSheetException("Enter a sheet id");
        }
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidSheetException("Sign in first");
        }
        repository.openOrCreate(id, by);
        sheet.set(new SheetResponse(id, repository.today(id).toString(), repository.archived(id)));
    }
}
