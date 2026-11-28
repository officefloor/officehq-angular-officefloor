package net.officefloor.hq.app.plan;

/** A plan: its id, person, amount (two decimals), start, every N days, end, and how many claims it has made. */
public record PlanResponse(long id, long personId, String amount, String start, int every, String end, int generated) {
}
