package net.officefloor.hq.app.person;

/** Whether the signed-in user watches the person now. */
public record WatchResponse(long personId, boolean watched) {
}
