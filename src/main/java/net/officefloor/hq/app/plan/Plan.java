package net.officefloor.hq.app.plan;

/** A plan as the screen shows it: its id, its person, amount (two decimals), start (ISO), every N
 *  days, end (ISO) and how many claims it has made so far. */
public record Plan(long id, long personId, String amount, String start, int every, String end, int generated) {
}
