package net.officefloor.hq.app.rate;

import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import net.officefloor.hq.app.asof.AsOfHistory;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** GET /api/sheets/{sheetId}/rates: the sheet's rate for each grade that has one, then the rates its parent sheets supply (marked inherited). */
public class ListRates {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = AsOfHistory.HEADER, required = false) String asOf,
            @RequestHeader(name = AsOfHistory.PREVIEW_HEADER, required = false) String preview, AsOfHistory history, RateStore store,
            ObjectResponse<List<Rate>> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        response.send(history.read(sheet, asOf, preview, () -> store.withInherited(sheet)));
    }
}
