package net.officefloor.hq.app.person;

/** Body of merging a person into another: the id of the person on the sheet they merge into. */
public record MergeRequest(Long intoId) {
}
