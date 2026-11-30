package net.officefloor.hq.app.person;

/** Whether the user now watches the person. */
public record WatchedResponse(long personId, String user, boolean watched) {
}
