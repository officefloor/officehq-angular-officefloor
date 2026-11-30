package net.officefloor.hq.app.rate;

/** What a rate preview found: how many open claims would show a different due, and the sum of the differences. */
public record RatePreviewResponse(int count, String diff) {
}
