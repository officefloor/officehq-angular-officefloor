package net.officefloor.hq.app.person;

/** Body of a move of a person in the list: the signed-in user and the direction, up or down. */
public record MoveRequest(String user, String direction) {
}
