package net.officefloor.hq.app.sheet;

import java.util.List;

/** The people of a sheet's tree for export, each row [sheet-id, name, grade, due-total]. */
public record TreeExportResponse(List<List<String>> rows) {
}
