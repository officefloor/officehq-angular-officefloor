package net.officefloor.hq.app.sheet;

/** The sheet after a grade merge, and how many people were given the other grade. */
public record GradeMergeResult(Sheet sheet, int merged) {
}
