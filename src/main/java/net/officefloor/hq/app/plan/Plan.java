package net.officefloor.hq.app.plan;

/** A plan as the screen shows it: its id, its person, amount (two decimals), start (ISO), every N
 *  days or monthly on a day of the month (the other null), end (ISO) and how many claims it has made
 *  so far, and its next dates: the first five plan dates after the sheet's today and on or before the end,
 *  comma and space separated. */
public record Plan(long id, long personId, String amount, String start, Integer every, Integer day, String end,
        int generated, String nextDates) {
}
