package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.util.List;

/**
 * A plan as the screen sees it: amount with two decimals, dates as yyyy-mm-dd, how many claims it has made,
 * whether it is paused, its amount changes (oldest first, as "<date> amount=<amount>"), and its next dates (the first five plan dates after the sheet's today and on or before the end).
 */
public record PlanResponse(long id, long personId, String amount, String start, Integer every, Integer day, String end, int generated,
        List<String> next, boolean paused, List<String> changes, String sheet) {
    public static PlanResponse from(Plan plan, LocalDate today) {
        return new PlanResponse(plan.id(), plan.personId(), plan.amount().setScale(2).toPlainString(),
                plan.start().toString(), plan.every(), plan.day(), plan.end().toString(), plan.generated(),
                plan.nextDates(today).stream().map(LocalDate::toString).toList(), plan.paused(),
                plan.changes().stream().map(c -> c.on() + " amount=" + c.amount().setScale(2).toPlainString()).toList(), plan.target());
    }
}
