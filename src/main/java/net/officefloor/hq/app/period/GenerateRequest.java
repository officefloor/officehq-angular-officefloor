package net.officefloor.hq.app.period;

/** Body of generating monthly periods: the from-date and the to-date (yyyy-mm-dd). */
public record GenerateRequest(String from, String to) {
}
