package net.officefloor.hq.app.plan;

/** Body of a plan added to a person: the signed-in user and the plan's values as typed (a blank start is the sheet's today). */
public record PlanRequest(String user, String amount, String start, String every, String end, String day, String sheet) {
}
