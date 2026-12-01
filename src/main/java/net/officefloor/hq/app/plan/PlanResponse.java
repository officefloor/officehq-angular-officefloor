package net.officefloor.hq.app.plan;

/** A plan as the screen shows it: whose it is, its amount, start, interval (days) or day of the month (the other null), end, and how many claims it has made. */
public record PlanResponse(long id, long personId, String amount, String start, Integer every, Integer day, String end, int generated) {
}
