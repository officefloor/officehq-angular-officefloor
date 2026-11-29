package net.officefloor.hq.app.rate;

import java.util.List;
import net.officefloor.hq.app.AsOfDate;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Responds with the rates set on the sheet, by grade (as they stood on the as-of date, when given). */
public class ListRates {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "asOf", required = false) String asOf,
            RateRepository repository, ObjectResponse<List<RateResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        var date = AsOfDate.parse(asOf);
        var log = repository.logOf(id, date);
        response.send((date == null ? repository.list(id) : repository.listAsOf(id, date)).stream()
                .map(r -> RateResponse.from(r, log)).toList());
    }
}
