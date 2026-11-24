package net.officefloor.hq.app.sheet;

/** The body of a request to clone a sheet: who clones it, and the id of the sheet to clone it to. */
public record CloneRequest(String user, String to) {
}
