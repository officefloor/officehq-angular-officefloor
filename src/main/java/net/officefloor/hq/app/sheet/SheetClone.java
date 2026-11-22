package net.officefloor.hq.app.sheet;

/** A request, bound and checked, to clone a sheet to another id. */
public record SheetClone(String sheetId, String user, String toSheetId) {
}
