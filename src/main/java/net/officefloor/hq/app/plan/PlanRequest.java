package net.officefloor.hq.app.plan;

/** The plan form's values as typed: amount, start date (yyyy-MM-dd, blank for the sheet's today),
 *  every (whole days, at least 1) and end date (yyyy-MM-dd). */
public record PlanRequest(String amount, String start, String every, String end) {
}
