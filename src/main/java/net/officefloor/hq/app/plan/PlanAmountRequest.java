package net.officefloor.hq.app.plan;

/** Request body to change a plan's amount: who is acting and the new amount as typed. */
public record PlanAmountRequest(String user, String amount) {
}
