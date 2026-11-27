package net.officefloor.hq.app.sheet;

/** The sheet after a bulk grade, with how many of the selected people were changed. */
public record BulkGradeResponse(SheetResponse sheet, int changed) {
}
