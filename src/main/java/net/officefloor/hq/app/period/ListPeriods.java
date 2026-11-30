package net.officefloor.hq.app.period;

import java.util.List;
import net.officefloor.hq.app.AsOfDate;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Responds with the periods on the sheet, by from-date (as they stood on the as-of date, when given: no locks, as a lock is not dated). */
public class ListPeriods {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "asOf", required = false) String asOf,
            PeriodRepository repository,
            net.officefloor.hq.app.claim.ClaimRepository claims, ObjectResponse<List<PeriodResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        var date = AsOfDate.parse(asOf);
        var openings = repository.openingsOf(id);
        var locked = date == null ? repository.lockedIds(id) : java.util.Set.<Long>of();
        var periods = date == null ? repository.list(id) : repository.listAsOf(id, date);
        // as of a date, the claims counted are those on the sheet then, as they stood then
        var counts = date == null ? repository.claimCountsOf(id) : countsAsOf(periods, claims.listAsOf(id, date));
        response.send(periods.stream()
                .map(p -> PeriodResponse.from(p, openings.getOrDefault(p.id(), java.util.Map.of()), locked.contains(p.id()),
                        counts.getOrDefault(p.id(), 0))).toList());
    }

    /** How many of the claims belong to each period (their due-by falls inside it), VOID and DELETED left out. */
    private static java.util.Map<Long, Integer> countsAsOf(List<Period> periods,
            List<net.officefloor.hq.app.claim.Claim> claims) {
        java.util.Map<Long, Integer> counts = new java.util.HashMap<>();
        for (Period p : periods) {
            for (var c : claims) {
                if (c.dueBy() == null || c.dueBy().isBefore(p.from()) || c.dueBy().isAfter(p.to())) continue;
                String status = c.status().name();
                if (status.equals("VOID") || status.equals("DELETED")) continue;
                counts.merge(p.id(), 1, Integer::sum);
            }
        }
        return counts;
    }
}
