package net.officefloor.hq.app.person;

/** The body of merging a person into another: the id of the person merged into and who makes the change. */
public record MergeRequest(Long intoId, String user) {
}
