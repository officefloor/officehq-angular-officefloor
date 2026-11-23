package net.officefloor.hq.app.person;

/** Body of merging a person into another: the id of the person (on the same sheet) to merge into. */
public record MergeRequest(Long intoId) {
}
