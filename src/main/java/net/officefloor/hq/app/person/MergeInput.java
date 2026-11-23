package net.officefloor.hq.app.person;

/** A merge's checked request: the id of the person to merge into. */
public record MergeInput(long intoId) {
}
