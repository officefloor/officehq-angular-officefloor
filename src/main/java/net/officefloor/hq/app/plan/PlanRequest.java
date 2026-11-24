package net.officefloor.hq.app.plan;

/** The plan form's values as typed: amount, start date (yyyy-MM-dd, blank for the sheet's today),
 *  every (whole days, at least 1) or day (of the month, 1 to 31; blank for a plan every N days) and end date (yyyy-MM-dd);
 *  sheet: the id of one of the sheet's descendants to make the claims on, blank for this sheet. */
public record PlanRequest(String amount, String start, String every, String end, String day, String sheet) {
}
