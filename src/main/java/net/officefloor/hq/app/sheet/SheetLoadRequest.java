package net.officefloor.hq.app.sheet;

/** Request body to load a sheet: who is loading it. */
public record SheetLoadRequest(String user) {
}
