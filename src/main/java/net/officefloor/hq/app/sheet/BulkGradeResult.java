package net.officefloor.hq.app.sheet;

/** The answer to a bulk grade: the sheet after it and how many selected people were changed. */
public record BulkGradeResult(Sheet sheet, int graded) {
}
