package net.officefloor.hq.app.rate;

import java.util.List;
import net.officefloor.hq.app.AsOfDate;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Responds with the rates set on each of the sheet's ancestors, nearest first (up to three levels): a
 * grade with no rate in force on the sheet falls back on them. None in an as-of view.
 */
public class ListInheritedRates {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "asOf", required = false) String asOf,
            RateRepository repository, ObjectResponse<List<List<RateResponse>>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        if (AsOfDate.parse(asOf) != null) {
            response.send(List.of());
            return;
        }
        response.send(repository.inherited(id).stream()
                .map(level -> level.stream().map(r -> RateResponse.from(r, repository.logOf(r.sheetId(), null))).toList()).toList());
    }
}
