package net.officefloor.hq.app.period;

import java.util.List;
import net.officefloor.hq.app.AsOfDate;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Responds with the periods on the sheet, by from-date (as they stood on the as-of date, when given). */
public class ListPeriods {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "asOf", required = false) String asOf,
            PeriodRepository repository, ObjectResponse<List<PeriodResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        var date = AsOfDate.parse(asOf);
        var openings = repository.openingsOf(id);
        var locked = repository.lockedIds(id);
        var counts = repository.claimCountsOf(id);
        response.send((date == null ? repository.list(id) : repository.listAsOf(id, date)).stream()
                .map(p -> PeriodResponse.from(p, openings.getOrDefault(p.id(), java.util.Map.of()), locked.contains(p.id()),
                        counts.getOrDefault(p.id(), 0))).toList());
    }
}
