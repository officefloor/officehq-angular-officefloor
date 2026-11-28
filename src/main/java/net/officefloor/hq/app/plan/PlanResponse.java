package net.officefloor.hq.app.plan;

/** A plan: its id, person, amount (two decimals), start, every N days or day of the month (null when every N days), end, how many claims it has made, and its next dates (the first five plan dates after the sheet's today, on or before the end, comma and space separated; none while paused), whether it is paused, and its amount changes oldest first ("<date> amount=<amount>"), and the descendant sheet it generates on (null: its own sheet). */
public record PlanResponse(long id, long personId, String amount, String start, int every, Integer day, String end, int generated, String nextDates, boolean paused, java.util.List<String> changes, String sheet) {
}
