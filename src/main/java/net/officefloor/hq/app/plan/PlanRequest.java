package net.officefloor.hq.app.plan;

/** A plan as typed into the form on a person's row. */
public record PlanRequest(String amount, String start, String every, String end, String day, String sheet) {
}
