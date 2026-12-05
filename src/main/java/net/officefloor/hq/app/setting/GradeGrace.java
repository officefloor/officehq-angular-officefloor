package net.officefloor.hq.app.setting;

/** A grade's grace days once read and checked; null days: none. */
public record GradeGrace(String grade, Integer days) {
}
