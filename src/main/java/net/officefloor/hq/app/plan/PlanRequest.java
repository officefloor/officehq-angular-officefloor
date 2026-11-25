package net.officefloor.hq.app.plan;

/** The body of a plan add: amount, start date, every N days, end date and the user. */
public record PlanRequest(String amount, String start, String every, String end, String user) {
}
