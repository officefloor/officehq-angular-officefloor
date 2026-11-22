package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A validated add or change of a person on a sheet (name trimmed, grade one of A, B, C); the date
 * the grade is in force from (null when left blank: the sheet's today); the version the form
 * loaded, when one was given; their own terms in days (null: none); their contact, trimmed and lower-cased (null: none);
 * their tags, sorted and comma separated ("": none; null: left as they are); the date the terms are in force from
 * (null: from the beginning of time). */
public record PersonChange(String sheetId, String user, String name, String grade, LocalDate gradeFrom, Long version, Integer terms, String contact, String tags,
        LocalDate termsFrom) {
    /** A change whose terms apply from the beginning of time. */
    public PersonChange(String sheetId, String user, String name, String grade, LocalDate gradeFrom, Long version, Integer terms, String contact, String tags) {
        this(sheetId, user, name, grade, gradeFrom, version, terms, contact, tags, null);
    }

    /** A change that leaves the person's tags as they are. */
    public PersonChange(String sheetId, String user, String name, String grade, LocalDate gradeFrom, Long version, Integer terms, String contact) {
        this(sheetId, user, name, grade, gradeFrom, version, terms, contact, null);
    }
}
