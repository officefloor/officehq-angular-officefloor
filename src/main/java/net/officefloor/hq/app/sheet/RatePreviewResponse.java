package net.officefloor.hq.app.sheet;

/** A rate preview: how many open and pending claims would show a different due, and the sum of the differences. */
public record RatePreviewResponse(int count, String diff) {
}
