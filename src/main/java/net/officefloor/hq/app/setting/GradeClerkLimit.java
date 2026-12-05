package net.officefloor.hq.app.setting;

/** A grade's own clerk limit once read and checked, in cents; null cents: none (the sheet's applies). */
public record GradeClerkLimit(String grade, Long cents) {
}
