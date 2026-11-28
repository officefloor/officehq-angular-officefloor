package net.officefloor.hq.app.sheet;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Load a sheet by id, starting an empty one when the id was never used. */
public class LoadSheet {
    public void load(@PathVariable("sheetId") String sheetId, @RequestBody LoadSheetRequest request,
            SheetRepository repository, ObjectResponse<SheetResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        repository.ensure(id, by);
        response.send(new SheetResponse(id, repository.today(id).toString(), repository.archived(id)));
    }
}
