package net.officefloor.hq.app.setting;

/** A proof threshold once read and checked, in cents: a claim whose due is above it needs a proof to be settled or approved; null: none. */
public record ProofThreshold(Long cents) {
}
