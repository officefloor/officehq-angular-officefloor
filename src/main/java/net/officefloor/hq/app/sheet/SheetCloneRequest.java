package net.officefloor.hq.app.sheet;

/** Request body to clone a sheet: who is cloning it and the id of the (never used) sheet to clone it to. */
public record SheetCloneRequest(String user, String to) {
}
