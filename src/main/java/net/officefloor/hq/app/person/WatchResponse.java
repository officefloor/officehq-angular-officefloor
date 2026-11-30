package net.officefloor.hq.app.person;

/** A user watches a person on the sheet. */
public record WatchResponse(long personId, String user) {
}
