package net.officefloor.hq.app.period;

import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's periods, earliest first. */
public class ListPeriods {
    public void list(@PathVariable("sheetId") String sheetId, PeriodRepository periods,
            ObjectResponse<List<PeriodResponse>> response) throws InvalidSheetException {
        response.send(periods.list(SheetIds.id(sheetId)));
    }
}
