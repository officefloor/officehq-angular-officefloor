package net.officefloor.hq.app.sheet;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}: the sheet, created on first use. */
public class LoadSheet {
    public void load(@PathVariable("sheetId") String sheetId, SheetStore store,
            ObjectResponse<SheetResponse> response) throws InvalidSheetRequestException {
        String id = SheetIds.check(sheetId);
        response.send(new SheetResponse(id, store.today(id).toString(), store.archived(id)));
    }
}
