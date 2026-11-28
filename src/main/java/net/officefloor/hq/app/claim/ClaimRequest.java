package net.officefloor.hq.app.claim;

/**
 * Who adds or edits a claim, and its fields: the person it belongs to (on add), the amount (0.00 or
 * more, up to two decimals; negative for a correction), the date (yyyy-mm-dd; blank takes the sheet's today), the
 * note, and the number of the SETTLED claim a correction corrects (blank for any other claim), and its
 * external reference (blank: none), and its tags (comma separated; blank: none).
 */
public record ClaimRequest(String by, Long personId, String amount, String date, String note, String corrects, String ref, String tags) {

    /** A claim with no tags. */
    public ClaimRequest(String by, Long personId, String amount, String date, String note, String corrects, String ref) {
        this(by, personId, amount, date, note, corrects, ref, null);
    }

    /** A claim with no external reference. */
    public ClaimRequest(String by, Long personId, String amount, String date, String note, String corrects) {
        this(by, personId, amount, date, note, corrects, null);
    }

    /** A claim that names nothing it corrects. */
    public ClaimRequest(String by, Long personId, String amount, String date, String note) {
        this(by, personId, amount, date, note, null);
    }
}
