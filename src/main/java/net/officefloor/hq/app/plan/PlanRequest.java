package net.officefloor.hq.app.plan;

/** Request body to add a plan to a person, and who is acting. Every value as typed. */
public record PlanRequest(String user, String amount, String start, String every, String end, String day, String sheet) {
}
