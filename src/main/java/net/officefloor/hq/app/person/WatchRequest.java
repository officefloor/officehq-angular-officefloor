package net.officefloor.hq.app.person;

/** The body of watching a person: whether to watch (true) or stop watching (false), and who. */
public record WatchRequest(Boolean on, String user) {
}
