package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A validated add or change of a person on a sheet (name trimmed, grade one of A, B, C); the date
 * the grade is in force from (null when left blank: the sheet's today); the version the form
 * loaded, when one was given; their own terms in days (null: none); their contact, trimmed and lower-cased (null: none). */
public record PersonChange(String sheetId, String user, String name, String grade, LocalDate gradeFrom, Long version, Integer terms, String contact) {
}
