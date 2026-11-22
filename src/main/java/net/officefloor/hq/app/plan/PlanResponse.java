package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.util.stream.Collectors;

/** A plan as the screen receives it; {@code nextDates} is its first five plan dates after the sheet's today and on or
 *  before its end, comma and space separated; {@code changes} its amount changes, oldest first, each as
 *  "<date> amount=<amount>"; {@code sheet} the descendant sheet its claims are made on (blank: none). */
public record PlanResponse(String id, String personId, String amount, String start, String every, String end, int generated, String day,
        String nextDates, String paused, java.util.List<String> changes, String sheet) {
    public static PlanResponse from(Plan p, LocalDate today) {
        return new PlanResponse(Long.toString(p.id()), Long.toString(p.personId()), p.amount().setScale(2).toPlainString(),
                p.start().toString(), p.every() == null ? "" : Integer.toString(p.every()), p.end().toString(), p.generated(),
                p.day() == null ? "" : Integer.toString(p.day()),
                p.nextDates(today, 5).stream().map(LocalDate::toString).collect(Collectors.joining(", ")),
                p.paused() ? "yes" : "no",
                p.changes().stream().map(c -> c.changedOn() + " amount=" + c.amount().setScale(2).toPlainString()).toList(),
                p.targetSheet() == null ? "" : p.targetSheet());
    }
}
