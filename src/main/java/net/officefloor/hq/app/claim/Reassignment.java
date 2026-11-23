package net.officefloor.hq.app.claim;

/** A claim's move: the name of the person it was moved from and of the one it was moved to. */
public record Reassignment(String from, String to) {
}
