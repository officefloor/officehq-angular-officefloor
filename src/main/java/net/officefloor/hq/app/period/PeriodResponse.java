package net.officefloor.hq.app.period;

import java.util.LinkedHashMap;
import java.util.Map;
import net.officefloor.hq.app.claim.Claim;

/**
 * A period as the screen shows it: its id, name and from and to dates (yyyy-mm-dd), whether it is closed and,
 * when closed, the due-total fixed at closing (two decimals; "" when open) and each person's due-total fixed
 * at closing, by person id (two decimals; empty when open), whether it is only soft-closed, and its
 * cap on each person's open claims in it ("" when none), and each person's carried figure fixed at closing, by
 * person id (two decimals; empty when open), and whether it is locked.
 */
public record PeriodResponse(String id, String name, String from, String to, boolean closed, String closedTotal,
        Map<String, String> personTotals, boolean soft, String cap, Map<String, String> personCarried,
        boolean locked) {
    public static PeriodResponse from(Period p) {
        Map<String, String> people = new LinkedHashMap<>();
        Map<String, String> carried = new LinkedHashMap<>();
        if (p.closed()) p.personTotalCents().forEach((id, cents) -> people.put(String.valueOf(id), Claim.money(cents)));
        if (p.closed()) p.carriedCents().forEach((id, cents) -> carried.put(String.valueOf(id), Claim.money(cents)));
        return new PeriodResponse(String.valueOf(p.id()), p.name(), p.from().toString(), p.to().toString(),
                p.closed(), p.closed() && p.closedTotalCents() != null ? Claim.money(p.closedTotalCents()) : "",
                people, p.closed() && p.soft(), p.cap() == null ? "" : String.valueOf(p.cap()), carried, p.locked());
    }
}
