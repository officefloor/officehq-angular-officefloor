package net.officefloor.hq.app.person;

/** Who merges a person, and the person (on the same sheet) they are merged into. */
public record MergeRequest(String by, Long intoId) {
}
