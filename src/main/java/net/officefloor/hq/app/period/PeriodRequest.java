package net.officefloor.hq.app.period;

/** Body of adding a period: its name and its from and to dates (yyyy-MM-dd), inclusive, and its cap on open claims per person (a whole number, blank for none). */
public record PeriodRequest(String name, String from, String to, String cap) {
}
