package net.officefloor.hq.app.sheet;

/** The sheet after a grade merge, with how many people were moved to the other grade. */
public record GradeMergeResponse(SheetResponse sheet, int merged) {
}
