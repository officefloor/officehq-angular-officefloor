package net.officefloor.hq.app.person;

/** A person on a sheet has named another person on it as their patron. */
public record PatronResponse(long personId, long patronId) {
}
