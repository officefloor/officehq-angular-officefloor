package net.officefloor.hq.app.sheet;

/**
 * A rate preview, as sent to the screen: how many OPEN and PENDING claims would show a different due, and the sum
 * of the differences (new due minus current due), two decimals, negative when lower.
 */
public record RatePreview(int count, String diff) {
}
