package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;

/** Closes a period: shared by a close by hand and the closes a change of the sheet's today makes. */
public final class PeriodCloser {
    private PeriodCloser() {
    }

    /**
     * Close an open period now: fix its due-total, each person's and each person's carried figure, and write PERIOD_CLOSED (ending
     * auto=yes for a close made by a change of the sheet's today). Returns the closed period.
     */
    public static PeriodResponse closeNow(String id, String by, PeriodResponse period, PeriodRepository periods,
            Rollup rollup, Audit audit, boolean auto) {
        return fixNow(id, by, period, periods, rollup, audit, auto, false);
    }

    /**
     * Soft-close an open period now: fix its due-total, each person's and each person's carried figure, and write PERIOD_SOFT_CLOSED;
     * claims dated inside it can still change. Returns the soft-closed period.
     */
    public static PeriodResponse softCloseNow(String id, String by, PeriodResponse period, PeriodRepository periods,
            Rollup rollup, Audit audit) {
        return fixNow(id, by, period, periods, rollup, audit, false, true);
    }

    private static PeriodResponse fixNow(String id, String by, PeriodResponse period, PeriodRepository periods,
            Rollup rollup, Audit audit, boolean auto, boolean soft) {
        String name = period.name();
        Map<Long, BigDecimal> byPerson = rollup.periodDueByPerson(id, LocalDate.parse(period.from()),
                LocalDate.parse(period.to()));
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (BigDecimal d : byPerson.values()) total = total.add(d);
        java.util.List<LocalDate[]> all = new java.util.ArrayList<>();
        for (PeriodResponse q : periods.list(id))
            all.add(new LocalDate[] { LocalDate.parse(q.from()), LocalDate.parse(q.to()) });
        Map<Long, BigDecimal> carried = rollup.carriedByPerson(id, LocalDate.parse(period.from()),
                LocalDate.parse(period.to()), all);
        Map<Long, BigDecimal> opening = periods.openings(id).get(name);
        if (opening != null)
            for (Map.Entry<Long, BigDecimal> e : opening.entrySet())
                if (carried.containsKey(e.getKey())) carried.merge(e.getKey(), e.getValue(), BigDecimal::add);
        if (soft) periods.softClose(id, name, total, byPerson, carried);
        else periods.close(id, name, total, byPerson, carried);
        periods.fixCuts(id, name, period.to());
        Map<String, String> personTotals = new LinkedHashMap<>();
        byPerson.forEach((k, v) -> personTotals.put(Long.toString(k), v.toPlainString()));
        audit.record((soft ? "PERIOD_SOFT_CLOSED" : "PERIOD_CLOSED") + " sheet=" + id + " by=" + by + " period=" + name + " total=" + total.toPlainString()
                + (auto ? " auto=yes" : ""));
        Map<String, String> personCarried = new LinkedHashMap<>();
        carried.forEach((k, v) -> personCarried.put(Long.toString(k), v.toPlainString()));
        return new PeriodResponse(name, period.from(), period.to(), !soft, total.toPlainString(), personTotals, soft,
                period.cap(), personCarried, opening == null ? Map.of() : openingText(opening));
    }

    private static Map<String, String> openingText(Map<Long, BigDecimal> opening) {
        Map<String, String> m = new LinkedHashMap<>();
        opening.forEach((k, v) -> m.put(Long.toString(k), v.toPlainString()));
        return m;
    }
}
