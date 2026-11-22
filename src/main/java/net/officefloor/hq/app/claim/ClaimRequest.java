package net.officefloor.hq.app.claim;

/** Request body to add or change a claim: who is acting, the amount, the date (blank for the sheet's today) the note, and the number of the claim a negative amount corrects, and the external reference (blank for none), and the tags (comma separated; blank for none). */
public record ClaimRequest(String user, String amount, String date, String note, String corrects, String ref, String tags) {
}
