package net.officefloor.hq.app.person;

/** Request body to move a person in the list: who is acting, and the direction ("up" or "down"). */
public record MoveRequest(String user, String direction) {
}
