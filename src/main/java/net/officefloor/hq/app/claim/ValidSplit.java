package net.officefloor.hq.app.claim;

/** A split read from the body: the amount to split off, in cents. */
public record ValidSplit(long amountCents) {
}
