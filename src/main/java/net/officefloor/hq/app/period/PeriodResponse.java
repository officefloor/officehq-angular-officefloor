package net.officefloor.hq.app.period;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A period as the screen receives it; {@code closedTotal} is the due-total fixed at closing (null while open),
 * {@code personTotals} each person's due-total fixed at closing, by person id (empty while open), {@code soft} whether it is soft-closed
 * (its figures fixed as when closed, but its claims can still change), {@code personCarried} each person's carried figure fixed at
 * closing, by person id (empty while open).
 */
public record PeriodResponse(String name, String from, String to, boolean closed, String closedTotal,
        Map<String, String> personTotals, boolean soft, Integer cap, Map<String, String> personCarried) {
    public static PeriodResponse from(Period p) {
        Map<String, String> totals = new LinkedHashMap<>();
        p.personTotals().forEach((id, t) -> totals.put(Long.toString(id), t.setScale(2).toPlainString()));
        Map<String, String> carried = new LinkedHashMap<>();
        p.personCarried().forEach((id, t) -> carried.put(Long.toString(id), t.setScale(2).toPlainString()));
        return new PeriodResponse(p.name(), p.from().toString(), p.to().toString(), p.closed(),
                p.closedTotal() == null ? null : p.closedTotal().toPlainString(), totals, p.soft(), p.cap(), carried);
    }
}
