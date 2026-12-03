package net.officefloor.hq.app.claim;

/**
 * Body of an add or edit of a claim: amount (required; negative for a correction), date (blank = sheet's
 * today), note, corrects (the number of the settled claim a correction corrects; blank for none), ref (an external
 * reference, surrounding spaces removed; blank for none).
 */
public record ClaimRequest(String amount, String date, String note, String corrects, String ref) {
    public ClaimRequest(String amount, String date, String note) {
        this(amount, date, note, null, null);
    }
}
