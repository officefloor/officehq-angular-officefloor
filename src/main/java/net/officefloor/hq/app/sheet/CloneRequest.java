package net.officefloor.hq.app.sheet;

/** Body of POST /api/sheets/{sheetId}/clone: the id of the (never used) sheet to clone to. */
public record CloneRequest(String to) {
}
