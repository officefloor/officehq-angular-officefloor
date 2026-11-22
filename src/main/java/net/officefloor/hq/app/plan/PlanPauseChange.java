package net.officefloor.hq.app.plan;

/** A validated pause ({@code pause} true) or resume of a plan. */
public record PlanPauseChange(String sheetId, String user, long planId, boolean pause) {
}
