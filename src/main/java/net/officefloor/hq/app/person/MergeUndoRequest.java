package net.officefloor.hq.app.person;

/** The body of undoing the last merge into a person: who makes the change. */
public record MergeUndoRequest(String user) {
}
