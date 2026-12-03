package net.officefloor.hq.app.period;

/** Body of adding a period: its name and its from and to dates (yyyy-mm-dd). */
public record PeriodRequest(String name, String from, String to) {
}
