package net.officefloor.hq.app.setting;

/** A grade's own proof threshold once read and checked, in cents; null cents: none (the sheet's applies). */
public record GradeProofThreshold(String grade, Long cents) {
}
