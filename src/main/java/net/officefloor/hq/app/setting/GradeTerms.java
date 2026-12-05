package net.officefloor.hq.app.setting;

/** A grade's own terms once read and checked, in days; null days: none (the grade uses the sheet's terms). */
public record GradeTerms(String grade, Integer days) {
}
