package net.officefloor.hq.app.holiday;

import java.util.List;
import net.officefloor.hq.app.AsOfDate;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Responds with the holidays on the sheet, earliest first (as they stood on the as-of date, when given). */
public class ListHolidays {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "asOf", required = false) String asOf,
            HolidayRepository repository, ObjectResponse<List<HolidayResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        var date = AsOfDate.parse(asOf);
        response.send((date == null ? repository.list(id) : repository.listAsOf(id, date)).stream()
                .map(d -> new HolidayResponse(d.toString())).toList());
    }
}
