package net.officefloor.hq.app.person;

/** The body of moving a person in the list: the direction ("up" or "down"), and who. */
public record MoveRequest(String direction, String user) {
}
