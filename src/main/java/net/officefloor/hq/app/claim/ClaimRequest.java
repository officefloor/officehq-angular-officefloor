package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of an add or edit of a claim: the signed-in user, the amount (a number with up to two
 * decimals, 0.00 or more), the date (yyyy-mm-dd; blank takes the sheet's today) and the note.
 */
public record ClaimRequest(@NotBlank String user, String amount, String date, String note) {
}
