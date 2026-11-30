package net.officefloor.hq.app.plan;

/** Body of a pause (paused true) or resume (paused false) of a plan: the signed-in user. */
public record PlanPauseRequest(String user, Boolean paused) {
}
