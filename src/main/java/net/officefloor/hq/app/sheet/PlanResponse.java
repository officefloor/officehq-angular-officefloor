package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.List;

/**
 * A plan on the sheet: its person, amount (two decimals), start date, every N days (or day of the month, null otherwise), end date, how many claims it
 * has generated so far, and its next dates: the first five plan dates after the sheet's today and on or before the end, leaving out dates skipped by a pause (none while paused), whether it is paused, and its amount changes, oldest first, as {@code <date> amount=<amount>}, and the descendant sheet its claims go to (null = this sheet).
 */
public record PlanResponse(long id, long personId, String amount, String start, int every, String end,
        int generated, Integer day, List<String> nextDates, boolean paused, List<String> changes, String sheet) {

    static PlanResponse of(SheetStore.Plan p, LocalDate today) {
        List<String> next = p.dates(p.end()).stream().filter(d -> d.isAfter(today) && !p.skipped(d)).limit(5)
                .map(LocalDate::toString).toList();
        return new PlanResponse(p.id(), p.personId(), p.amount().toPlainString(), p.start().toString(), p.every(),
                p.end().toString(), p.made().size(), p.day(), next, p.pausedOn() != null,
                p.changes().stream().map(c -> c.replace("=", " amount=")).toList(), p.targetSheet());
    }
}
