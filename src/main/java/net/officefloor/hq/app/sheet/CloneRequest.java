package net.officefloor.hq.app.sheet;

/** Body of cloning the sheet: the id of the (empty) sheet to clone it to. */
public record CloneRequest(String toSheet) {
}
