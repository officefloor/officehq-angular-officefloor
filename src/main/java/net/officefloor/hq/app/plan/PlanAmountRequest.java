package net.officefloor.hq.app.plan;

/** Who changes a plan's amount, and the new amount (0.00 or more, up to two decimals). */
public record PlanAmountRequest(String by, String amount) {
}
