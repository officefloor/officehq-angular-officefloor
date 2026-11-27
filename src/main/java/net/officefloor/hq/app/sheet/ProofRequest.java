package net.officefloor.hq.app.sheet;

/** The kind of a proof being added: receipt or photo; null or blank when none was chosen (a receipt). */
public record ProofRequest(String kind) {
}
