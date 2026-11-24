package net.officefloor.hq.app.period;

/** A period of a sheet as the screen shows it: its name and its from and to dates (yyyy-mm-dd, both inclusive). */
public record Period(String name, String from, String to) {
}
