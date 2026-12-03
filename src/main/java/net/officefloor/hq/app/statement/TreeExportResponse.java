package net.officefloor.hq.app.statement;

/** The people of a sheet's tree, each row [sheet id, name, grade, due-total]. */
public record TreeExportResponse(java.util.List<java.util.List<String>> rows) {
}
