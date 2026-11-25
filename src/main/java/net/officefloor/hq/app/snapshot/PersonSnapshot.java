package net.officefloor.hq.app.snapshot;

/** One snapshot line of a person: the day being left (yyyy-mm-dd) and their due-total on it. */
public record PersonSnapshot(long personId, String day, String dueTotal) {
}
