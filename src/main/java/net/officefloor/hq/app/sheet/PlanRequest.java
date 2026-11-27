package net.officefloor.hq.app.sheet;

/** The body of adding a plan to a person: amount, start date, every N days or day of the month, end date and the descendant sheet the claims go to (blank = this sheet; as typed). */
public record PlanRequest(String amount, String start, String every, String day, String end, String sheet) {
}
