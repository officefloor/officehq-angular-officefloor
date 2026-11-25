package net.officefloor.hq.app.plan;

/** The body of a plan add: amount, start date, every N days or a day of the month, end date and the user. */
public record PlanRequest(String amount, String start, String every, String day, String end, String user) {
}
