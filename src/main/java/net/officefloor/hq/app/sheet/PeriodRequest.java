package net.officefloor.hq.app.sheet;

/** Body of adding a period: its name and its from and to dates (yyyy-MM-dd), inclusive; cap: the most OPEN or PENDING
 *  claims a person may have in it, a whole number (blank for none). */
public record PeriodRequest(String name, String from, String to, String cap) {
}
