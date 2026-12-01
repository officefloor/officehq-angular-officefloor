package net.officefloor.hq.app.claim;

/** A validated proof being added: the user adding it, and the kind chosen (null: none chosen, a receipt). */
public record ClaimProof(String user, String kind) {
}
