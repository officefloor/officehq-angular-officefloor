package net.officefloor.hq.app.sheet;

/** The body of a merge of a person into another: the id of the person they are merged into. */
public record MergeRequest(Long into) {
}
