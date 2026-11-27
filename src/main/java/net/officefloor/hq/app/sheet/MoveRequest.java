package net.officefloor.hq.app.sheet;

/** The body of a move: "up" to swap the person with the one above them in the list, "down" with the one below. */
public record MoveRequest(String direction) {
}
