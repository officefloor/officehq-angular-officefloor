package net.officefloor.hq.app.person;

/** Body of moving a person in the list: "up" (swap with the one above) or "down" (with the one below). */
public record MoveRequest(String direction) {
}
