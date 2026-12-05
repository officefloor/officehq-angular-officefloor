package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.claim.Claim;

/** A plan as the screen shows it, with its next dates after the sheet's today (comma and space separated)
 * whether it is paused now and its amount changes, oldest first, each as {@code <date> amount=<amount>}. */
public record PlanResponse(String id, String personId, String amount, String start, int every, String end,
        int generated, Integer day, String nextDates, boolean paused, java.util.List<String> changes, String sheet) {
    /** How many next dates a plan shows. */
    public static final int NEXT_DATES = 5;

    public static PlanResponse from(Plan p, java.time.LocalDate today) {
        return new PlanResponse(String.valueOf(p.id()), String.valueOf(p.personId()), Claim.money(p.amountCents()),
                p.start().toString(), p.every(), p.end().toString(), p.generated(),
                p.monthly() ? p.day() : null,
                String.join(", ", p.nextDates(today, NEXT_DATES).stream().map(Object::toString).toList()),
                p.paused(),
                p.changes().stream().map(c -> c.changedOn() + " amount=" + Claim.money(c.amountCents())).toList(),
                p.targetSheetId() == null ? "" : p.targetSheetId());
    }
}
