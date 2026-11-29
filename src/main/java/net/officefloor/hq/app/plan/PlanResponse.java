package net.officefloor.hq.app.plan;

/** A plan as the screen sees it: amount with two decimals, dates as yyyy-mm-dd, and how many claims it has made. */
public record PlanResponse(long id, long personId, String amount, String start, Integer every, Integer day, String end, int generated) {
    public static PlanResponse from(Plan plan) {
        return new PlanResponse(plan.id(), plan.personId(), plan.amount().setScale(2).toPlainString(),
                plan.start().toString(), plan.every(), plan.day(), plan.end().toString(), plan.generated());
    }
}
