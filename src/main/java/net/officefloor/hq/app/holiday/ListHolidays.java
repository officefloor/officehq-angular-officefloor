package net.officefloor.hq.app.holiday;

import net.officefloor.hq.app.history.AsOf;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** The sheet's holidays (as they stood at the end of the as-of date, when given). */
public class ListHolidays {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asof", required = false) String asof, ChangeHistory history,
            HolidayRepository holidays, ObjectResponse<HolidaysResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        response.send(AsOf.read(history, id, asof, () -> new HolidaysResponse(holidays.list(id)),
                jdbc -> new HolidaysResponse(new HolidayRepository(jdbc).list(id))));
    }
}
