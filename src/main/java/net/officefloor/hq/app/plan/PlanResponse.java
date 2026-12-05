package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.claim.Claim;

/** A plan as the screen shows it. */
public record PlanResponse(String id, String personId, String amount, String start, int every, String end,
        int generated, Integer day) {
    public static PlanResponse from(Plan p) {
        return new PlanResponse(String.valueOf(p.id()), String.valueOf(p.personId()), Claim.money(p.amountCents()),
                p.start().toString(), p.every(), p.end().toString(), p.generated(),
                p.monthly() ? p.day() : null);
    }
}
