package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of an add or edit of a claim: the signed-in user, the amount (a number with up to two
 * decimals; below zero only for a correction), the date (yyyy-mm-dd; blank takes the sheet's today),
 * the note, and corrects: the number of the SETTLED claim of the same person a correction corrects
 * (blank for a claim that is not a correction), and ref: the claim's external reference (blank for none), and tags: comma separated (blank for none; absent on an edit keeps them).
 */
public record ClaimRequest(@NotBlank String user, String amount, String date, String note, String corrects, String ref, String tags) {
}
