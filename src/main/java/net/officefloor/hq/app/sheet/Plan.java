package net.officefloor.hq.app.sheet;

/** A person's plan, as sent to the screen: its amount (two decimals), start and end dates (yyyy-MM-dd), every how
 *  many days or the day of the month it runs on (the other null), and how many claims it has made so far. */
public record Plan(long id, long personId, String amount, String start, Integer every, Integer day, String end,
        int generated) {
}
