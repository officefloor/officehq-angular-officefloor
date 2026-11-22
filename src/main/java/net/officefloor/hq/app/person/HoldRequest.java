package net.officefloor.hq.app.person;

/** Request body to put a person on hold ({@code held} true) or take them off it (false), and who is acting. */
public record HoldRequest(String user, Boolean held) {
}
