package net.officefloor.hq.app.period;

/** Body of generating monthly periods: a from-date and a to-date (yyyy-MM-dd); blank takes a default. */
public record GeneratePeriodsRequest(String from, String to) {
}
