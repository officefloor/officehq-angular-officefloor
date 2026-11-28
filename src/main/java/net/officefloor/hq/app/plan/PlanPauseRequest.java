package net.officefloor.hq.app.plan;

/** Who pauses (paused true) or resumes (paused false) a plan. */
public record PlanPauseRequest(String by, Boolean paused) {
}
