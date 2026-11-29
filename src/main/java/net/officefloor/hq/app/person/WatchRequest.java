package net.officefloor.hq.app.person;

/** Body of a watch toggle: the signed-in user and whether they start (true) or stop (false) watching. */
public record WatchRequest(String user, Boolean on) {
}
