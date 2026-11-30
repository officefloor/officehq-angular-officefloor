package net.officefloor.hq.app.plan;

/** Body of a change of a plan's amount: the signed-in user and the new amount. */
public record PlanAmountRequest(String user, String amount) {
}
