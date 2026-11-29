package net.officefloor.hq.app.sheet;

/** Body of a sheet clone: the signed-in user and the id of the sheet to clone this one to. */
public record CloneRequest(String user, String toSheet) {
}
