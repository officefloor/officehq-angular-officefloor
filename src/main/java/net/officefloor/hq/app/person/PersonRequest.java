package net.officefloor.hq.app.person;

/**
 * Who adds or edits a person, and the person's name and grade (A, B or C). An edit carries the
 * version of the person it was made from, and the date the grade applies from (yyyy-mm-dd; blank:
 * the sheet's today), and their own terms in days (blank: none). A person's first grade applies from the beginning of time, so an add ignores it.
 * Their contact (blank: none).
 */
public record PersonRequest(String by, String name, String grade, Long version, String gradeFrom, String terms,
        String contact) {
}
