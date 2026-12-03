package net.officefloor.hq.app.person;

/** Body of watching a person: whether the signed-in user is to watch them (true) or stop (false). */
public record WatchRequest(Boolean on) {
}
