package net.officefloor.hq.app.sheet;

/** Body of an add or edit of a claim: amount, date (yyyy-MM-dd; blank for the sheet's today) and note. */
public record ClaimRequest(String amount, String date, String note) {
}
