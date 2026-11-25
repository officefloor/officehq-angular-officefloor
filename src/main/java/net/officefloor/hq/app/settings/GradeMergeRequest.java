package net.officefloor.hq.app.settings;

/** Merge grade {@code from} into grade {@code into}, by the signed-in user. */
public record GradeMergeRequest(String from, String into, String user) {
}
