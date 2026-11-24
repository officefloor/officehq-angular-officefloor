package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.SheetResponse;

/** The answer to a grade merge: the sheet as it is now and how many people were given the other grade. */
public record GradeMergeResponse(SheetResponse sheet, int merged) {
}
