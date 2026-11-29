package net.officefloor.hq.app.claim;

/** A checked addition of a proof to a claim: its kind, and whether that kind was chosen (else a receipt). */
public record ValidProof(String sheetId, String user, ProofKind kind, boolean kindChosen) {
}
