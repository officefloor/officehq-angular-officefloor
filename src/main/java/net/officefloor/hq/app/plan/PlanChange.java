package net.officefloor.hq.app.plan;

/** One change of a plan's amount: the day it was made (yyyy-mm-dd) and the new amount. */
public record PlanChange(String date, String amount) {
}
