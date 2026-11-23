package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.SheetResponse;

/** The answer to a bulk grade: the sheet as it is now and how many people were changed. */
public record BulkGradeResponse(SheetResponse sheet, int graded) {
}
