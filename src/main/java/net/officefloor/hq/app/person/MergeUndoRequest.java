package net.officefloor.hq.app.person;

/** Body of undoing the last merge into a person: the signed-in user. */
public record MergeUndoRequest(String user) {
}
