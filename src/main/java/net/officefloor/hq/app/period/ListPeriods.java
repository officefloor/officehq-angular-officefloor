package net.officefloor.hq.app.period;

import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/periods: the sheet's periods, by from-date. */
public class ListPeriods {
    public void list(@PathVariable("sheetId") String sheetId, PeriodStore store,
            ObjectResponse<List<Period>> response) throws InvalidSheetRequestException {
        response.send(store.list(SheetIds.check(sheetId)));
    }
}
