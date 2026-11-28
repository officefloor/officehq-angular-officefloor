package net.officefloor.hq.app.plan;

/**
 * Who adds a plan, the person it belongs to, and its fields: the amount (0.00 or more, up to two decimals),
 * the start date (yyyy-mm-dd; blank takes the sheet's today), every N days (a whole number, at least 1) or monthly on a day
 * of the month (1 to 31; when given, every is not used), and
 * the end date (yyyy-mm-dd, on or after the start), and optionally the id of one of the sheet's descendants to generate on.
 */
public record PlanRequest(String by, Long personId, String amount, String start, String every, String day, String end, String sheet) {
}
