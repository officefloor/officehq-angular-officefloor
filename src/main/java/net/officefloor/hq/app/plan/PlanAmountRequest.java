package net.officefloor.hq.app.plan;

/** The body of a plan amount change: the new amount and the user. */
public record PlanAmountRequest(String amount, String user) {
}
