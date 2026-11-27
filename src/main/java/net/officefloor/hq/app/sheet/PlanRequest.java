package net.officefloor.hq.app.sheet;

/** The body of adding a plan to a person: amount, start date, every N days or day of the month, and end date (as typed). */
public record PlanRequest(String amount, String start, String every, String day, String end) {
}
