package net.officefloor.hq.app.sheet;

/** A request, bound and checked, to archive a sheet. */
public record SheetArchive(String sheetId, String user) {
}
