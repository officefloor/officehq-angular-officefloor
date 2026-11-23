package net.officefloor.hq.app.period;

/** Body of adding a period: its name and its from and to dates (yyyy-MM-dd), inclusive. */
public record PeriodRequest(String name, String from, String to) {
}
