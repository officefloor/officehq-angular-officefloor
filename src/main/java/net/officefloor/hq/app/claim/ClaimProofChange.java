package net.officefloor.hq.app.claim;

/** A validated addition of a proof to a claim; {@code kind} is the kind chosen (receipt or photo), null when none was chosen (a receipt). */
public record ClaimProofChange(String sheetId, String user, String kind) {
}
