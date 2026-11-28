package net.officefloor.hq.app.plan;

/** A plan: its id, person, amount (two decimals), start, every N days or day of the month (null when every N days), end, and how many claims it has made. */
public record PlanResponse(long id, long personId, String amount, String start, int every, Integer day, String end, int generated) {
}
