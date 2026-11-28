package net.officefloor.hq.app.plan;

/**
 * Who adds a plan, the person it belongs to, and its fields: the amount (0.00 or more, up to two decimals),
 * the start date (yyyy-mm-dd; blank takes the sheet's today), every N days (a whole number, at least 1) and
 * the end date (yyyy-mm-dd, on or after the start).
 */
public record PlanRequest(String by, Long personId, String amount, String start, String every, String end) {
}
