package net.officefloor.hq.app.person;

/** The body of a watch: whether the signed-in user is to watch the person (true) or stop (false). */
public record WatchRequest(Boolean watched) {
}
