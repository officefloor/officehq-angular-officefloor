package net.officefloor.hq.app.person;

/** Request body to start ({@code on} true) or stop watching a person, and who is acting. */
public record WatchRequest(String user, Boolean on) {
}
