package net.officefloor.hq.app.rate;

/** A rate preview's answer: how many claims would show a different due, and the sum of the
 *  differences (new due minus current due, two decimals, negative when lower). */
public record RatePreviewResponse(int count, String diff) {
}
