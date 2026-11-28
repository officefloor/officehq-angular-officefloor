package net.officefloor.hq.app.period;

/** Who generates monthly periods, and the from and to dates (yyyy-mm-dd) whose months they cover. */
public record GeneratePeriodsRequest(String by, String from, String to) {
}
