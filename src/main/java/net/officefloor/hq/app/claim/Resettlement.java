package net.officefloor.hq.app.claim;

/** A re-settled claim's previous and new fixed figures, as audited ("n/a" for none). */
public record Resettlement(String oldDue, String newDue) {
}
