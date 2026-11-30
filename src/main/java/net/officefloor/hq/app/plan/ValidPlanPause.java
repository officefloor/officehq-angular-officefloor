package net.officefloor.hq.app.plan;

/** A checked pause (paused true) or resume of the plan, by the user, of the person named. */
public record ValidPlanPause(String sheetId, String user, boolean paused, Plan plan, String personName) {
}
