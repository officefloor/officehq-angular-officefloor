package net.officefloor.hq.app.person;

/** Whether the signed-in user watches a person. */
public record WatchState(long personId, boolean watched) {
}
