package net.officefloor.hq.app.person;

/** Who moves a person, and which way: "up" (towards the top of the list) or "down". */
public record MoveRequest(String by, String direction) {
}
