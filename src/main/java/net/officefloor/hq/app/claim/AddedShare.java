package net.officefloor.hq.app.claim;

/** The share just added to a claim, with its holder's name. */
public record AddedShare(String name, ClaimShare share) {
}
