package net.officefloor.hq.app.claim;

/** The kind of a proof being added, once read and checked: receipt or photo; chosen false when none was chosen (a receipt). */
public record ProofKind(String kind, boolean chosen) {
}
