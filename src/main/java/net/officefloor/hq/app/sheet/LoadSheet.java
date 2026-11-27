package net.officefloor.hq.app.sheet;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Load a sheet by id, starting an empty one when the id was never used. */
public class LoadSheet {
    public void load(@PathVariable("sheetId") String sheetId, @RequestBody LoadSheetRequest request,
            SheetRepository repository, ObjectResponse<SheetResponse> response) throws InvalidSheetException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || id.length() > 200) throw new InvalidSheetException("Enter a sheet id.");
        String by = request == null || request.by() == null ? "" : request.by().trim();
        if (by.isEmpty()) throw new InvalidSheetException("Sign in first.");
        repository.ensure(id, by);
        response.send(new SheetResponse(id));
    }
}
