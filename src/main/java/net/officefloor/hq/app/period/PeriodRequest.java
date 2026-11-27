package net.officefloor.hq.app.period;

/** Who adds a period, its name and its from and to dates (yyyy-mm-dd, both inclusive). */
public record PeriodRequest(String by, String name, String from, String to) {
}
