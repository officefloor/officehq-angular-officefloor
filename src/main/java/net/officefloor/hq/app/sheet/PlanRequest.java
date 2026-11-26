package net.officefloor.hq.app.sheet;

/** Body of adding a plan to a person: amount, start date, every N days or a day of the month,
 *  end date and the descendant sheet its claims go to (blank: none), as typed. */
public record PlanRequest(String amount, String start, String every, String day, String end, String sheet) {
}
