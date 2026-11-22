package net.officefloor.hq.app.plan;

/** Request body to pause or resume a plan: who is acting. */
public record PlanPauseRequest(String user) {
}
