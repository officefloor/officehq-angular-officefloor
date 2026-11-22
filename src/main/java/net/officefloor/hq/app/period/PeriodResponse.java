package net.officefloor.hq.app.period;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A period as the screen receives it; {@code closedTotal} is the due-total fixed at closing (null while open),
 * {@code personTotals} each person's due-total fixed at closing, by person id (empty while open), {@code soft} whether it is soft-closed
 * (its figures fixed as when closed, but its claims can still change), {@code personCarried} each person's carried figure fixed at
 * closing, by person id (empty while open), {@code personOpening} each person's opening balance pasted for it, by person id
 * (added to their live carried figure while it is open), {@code locked} whether a steward has locked it (it cannot be reopened),
 * {@code poolCuts} every pool member's cut fixed at closing, by pool name then member key (empty while open).
 */
public record PeriodResponse(String name, String from, String to, boolean closed, String closedTotal,
        Map<String, String> personTotals, boolean soft, Integer cap, Map<String, String> personCarried,
        Map<String, String> personOpening, boolean locked, Map<String, Map<String, String>> poolCuts) {
    public static PeriodResponse from(Period p) {
        return from(p, Map.of());
    }

    public static PeriodResponse from(Period p, Map<Long, java.math.BigDecimal> openings) {
        return from(p, openings, Map.of());
    }

    /** As {@link #from(Period)}, with each person's opening balance for it. */
    public static PeriodResponse from(Period p, Map<Long, java.math.BigDecimal> openings,
            Map<String, Map<String, java.math.BigDecimal>> poolCuts) {
        Map<String, Map<String, String>> cuts = new LinkedHashMap<>();
        if (p.fixed()) {
            poolCuts.forEach((pool, byMember) -> {
                Map<String, String> shown = new LinkedHashMap<>();
                byMember.forEach((k, c) -> shown.put(k, c.setScale(2).toPlainString()));
                cuts.put(pool, shown);
            });
        }
        Map<String, String> opening = new LinkedHashMap<>();
        openings.forEach((id, t) -> opening.put(Long.toString(id), t.setScale(2).toPlainString()));
        Map<String, String> totals = new LinkedHashMap<>();
        p.personTotals().forEach((id, t) -> totals.put(Long.toString(id), t.setScale(2).toPlainString()));
        Map<String, String> carried = new LinkedHashMap<>();
        p.personCarried().forEach((id, t) -> carried.put(Long.toString(id), t.setScale(2).toPlainString()));
        return new PeriodResponse(p.name(), p.from().toString(), p.to().toString(), p.closed(),
                p.closedTotal() == null ? null : p.closedTotal().toPlainString(), totals, p.soft(), p.cap(), carried, opening, p.locked(), cuts);
    }
}
