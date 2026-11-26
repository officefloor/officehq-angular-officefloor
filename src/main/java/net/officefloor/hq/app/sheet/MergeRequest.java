package net.officefloor.hq.app.sheet;

/** Body of merging a person into another: the id of the other person of the sheet they are merged into. */
public record MergeRequest(Long intoId) {
}
