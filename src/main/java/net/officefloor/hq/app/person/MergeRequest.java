package net.officefloor.hq.app.person;

/** The body of merging a person: the id of the person on the sheet they are merged into. */
public record MergeRequest(String intoId) {
}
