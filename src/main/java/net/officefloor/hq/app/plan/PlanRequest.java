package net.officefloor.hq.app.plan;

/** Body of adding a plan: amount, start date (blank: the sheet's today), every N days or monthly day, end date, and the descendant sheet whose same-named person the claims are generated for (blank: this sheet). */
public record PlanRequest(String amount, String start, String every, String day, String end, String sheet) {
}
