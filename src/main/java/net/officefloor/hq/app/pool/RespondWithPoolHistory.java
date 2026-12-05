package net.officefloor.hq.app.pool;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.history.AsOfView;
import net.officefloor.hq.app.history.SheetHistory;
import net.officefloor.hq.app.history.SheetSnapshot;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Responds with, for each of the sheet's periods (by from-date; at the screen's as-of date, those as they stood at
 * the end of it), the pools, the pot and the people's retirements and holds as they stood at the end of its to-date
 * (none of them when no change was made by then); a closed or soft-closed period's as they stood when it was closed.
 */
public class RespondWithPoolHistory {
    public void respond(@PathVariable("sheetId") String sheetId, HttpServletRequest request,
            PeriodRepository periods, SheetHistory history, ObjectResponse<List<PoolHistoryResponse>> response) {
        String sheet = sheetId.trim();
        LocalDate asOf = AsOfView.of(request);
        List<Period> list = asOf != null ? history.asOfOrEmpty(sheet, asOf).periods() : periods.list(sheet);
        List<PoolHistoryResponse> out = new ArrayList<>();
        for (Period period : list) {
            FrozenPools frozen = period.closed() ? period.frozenPools() : null;
            if (frozen != null) {
                out.add(new PoolHistoryResponse(period.name(), period.to().toString(), frozen.pot(),
                        frozen.pools() != null ? frozen.pools() : List.of(), frozen.retired(), frozen.held(),
                        frozen.day(), true));
                continue;
            }
            LocalDate day = period.to();
            SheetSnapshot then = history.asOfOrEmpty(sheet, day);
            List<String> retired = new ArrayList<>();
            List<String> held = new ArrayList<>();
            for (Person p : then.people()) {
                if (p.retired()) retired.add(String.valueOf(p.id()));
                if (p.holds() != null && p.holds().stream().anyMatch(h -> h.covers(day))) held.add(String.valueOf(p.id()));
            }
            String pot = then.pot() == null ? "" : money(then.pot());
            List<PoolResponse> pools = then.pools() != null ? then.pools() : List.of();
            out.add(new PoolHistoryResponse(period.name(), day.toString(), pot, pools, retired, held, day.toString(), false));
        }
        response.send(out);
    }

    private static String money(long cents) {
        String sign = cents < 0 ? "-" : "";
        long a = Math.abs(cents);
        return sign + (a / 100) + "." + String.format("%02d", a % 100);
    }
}
