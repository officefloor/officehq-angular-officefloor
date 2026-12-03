package net.officefloor.hq.app.rate;

import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/rates: the sheet's rate for each grade that has one. */
public class ListRates {
    public void list(@PathVariable("sheetId") String sheetId, RateStore store,
            ObjectResponse<List<Rate>> response) throws InvalidSheetRequestException {
        response.send(store.list(SheetIds.check(sheetId)));
    }
}
