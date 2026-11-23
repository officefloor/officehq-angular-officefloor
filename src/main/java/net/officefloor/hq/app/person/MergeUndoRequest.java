package net.officefloor.hq.app.person;

/** Request body to undo the last merge into a person: who is acting. */
public record MergeUndoRequest(String user) {
}
