package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.history.SheetHistories;
import net.officefloor.hq.app.history.SheetState;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Respond with the cut history of the sheet's pools: for every period whose to-date is on or before the
 *  sheet's today (in from-date order), each member of each pool shown now gets their cut as it stood at the
 *  end of that period, worked out from the sheet as it stood then (its pools, their members, the pot and the
 *  holds; see {@link SheetHistories#asOf}), with that day as the sheet's today; "" when there was none. A
 *  closed or soft-closed period instead shows the cut fixed when it was closed (see {@link Period#closedCutOf}),
 *  live again once reopened. With an
 *  as-of date ({@code asOf}, yyyy-MM-dd) the date stands in for the sheet's today. A sheet never loaded has
 *  none. Reads only. */
public class RespondWithCutHistory {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void respond(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asOf", required = false) String asOf, SheetRepository sheets,
            PersonRepository people, PeriodRepository periods, SheetHistories histories,
            jakarta.servlet.http.HttpServletRequest http,
            ObjectResponse<CutHistoryResponse> response) throws InvalidTodayException {
        Sheet sheet = sheets.findById(sheetId.trim()).orElse(null);
        if (sheet == null) {
            response.send(new CutHistoryResponse(List.of()));
            return;
        }
        LocalDate today = sheet.getToday();
        List<SheetResponse.PoolRow> shown;
        List<Period> ended;
        if (asOf != null && !asOf.isBlank()) {
            try {
                today = LocalDate.parse(asOf.trim(), ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidTodayException("The as-of date must be a real date (yyyy-mm-dd).");
            }
            SheetState state = histories.asOf(sheet, today);
            shown = SheetResponse.pools(state.sheet, state.people);
            ended = state.periods;
        } else if (PreviewDate.of(http) != null) {
            today = PreviewDate.of(http);
            SheetState state = histories.preview(sheet, today);
            shown = SheetResponse.pools(state.sheet, state.people);
            ended = state.periods;
        } else {
            shown = SheetResponse.pools(sheet, people.findBySheetIdOrderByPositionAscIdAsc(sheet.getId()));
            ended = periods.findBySheetIdOrderByFromAsc(sheet.getId());
        }
        LocalDate last = today;
        ended = ended.stream().filter(p -> !p.getTo().isAfter(last))
                .sorted(java.util.Comparator.comparing(Period::getFrom)).toList();
        List<CutHistoryResponse.CutRow> cuts = new ArrayList<>();
        Map<LocalDate, Map<String, String>> byDay = new HashMap<>();
        for (Period period : ended) {
            // A closed (or soft-closed) period shows each member's cut fixed when it was closed.
            Map<String, String> then = byDay.computeIfAbsent(period.getTo(), day -> {
                SheetState state = histories.asOf(sheet, day);
                Map<String, String> found = new HashMap<>();
                for (SheetResponse.PoolRow pool : SheetResponse.pools(state.sheet, state.people)) {
                    for (SheetResponse.PoolMemberRow m : pool.members()) {
                        found.put(pool.name() + "\n" + key(m), m.cut());
                    }
                }
                return found;
            });
            for (SheetResponse.PoolRow pool : shown) {
                for (SheetResponse.PoolMemberRow m : pool.members()) {
                    String fixed = period.closedCutOf(SheetResponse.cutKey(pool, m));
                    cuts.add(new CutHistoryResponse.CutRow(pool.name(), key(m), period.getName(),
                            fixed != null ? fixed : then.getOrDefault(pool.name() + "\n" + key(m), "")));
                }
            }
        }
        response.send(new CutHistoryResponse(cuts));
    }

    /** A member's key: "pool-&lt;name&gt;" for a pool as the member, else the person's id. */
    private static String key(SheetResponse.PoolMemberRow m) {
        return m.memberPool().isEmpty() ? String.valueOf(m.personId()) : "pool-" + m.memberPool();
    }
}
