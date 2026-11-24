package net.officefloor.hq.app.claim;

/** A validated proof to add: its kind (receipt or photo), and whether that kind was chosen. */
public record ProofInput(String kind, boolean chosen) {
}
