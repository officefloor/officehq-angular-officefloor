package net.officefloor.hq.app.claim;

/** A validated open or cancel of a claim's editor: the user doing it. */
public record ClaimLock(String user) {
}
