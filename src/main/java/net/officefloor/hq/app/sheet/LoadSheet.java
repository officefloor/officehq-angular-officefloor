package net.officefloor.hq.app.sheet;

import net.officefloor.web.ObjectResponse;
import net.officefloor.hq.app.asof.AsOfHistory;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** GET /api/sheets/{sheetId}: the sheet, created on first use. */
public class LoadSheet {
    public void load(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = AsOfHistory.HEADER, required = false) String asOf, AsOfHistory history, SheetStore store,
            ObjectResponse<SheetResponse> response) throws InvalidSheetRequestException {
        String id = SheetIds.check(sheetId);
        response.send(history.read(id, asOf, () -> new SheetResponse(id, store.today(id).toString(), store.archived(id))));
    }
}
