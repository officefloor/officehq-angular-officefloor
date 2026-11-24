package net.officefloor.hq.app.settings;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/holidays: the sheet's holidays (yyyy-mm-dd), in date order. */
public class ListHolidays {
    public void list(@PathVariable("sheetId") String sheetId, HolidayStore store, ObjectResponse<List<String>> response) {
        response.send(store.list(sheetId == null ? "" : sheetId.trim()));
    }
}
