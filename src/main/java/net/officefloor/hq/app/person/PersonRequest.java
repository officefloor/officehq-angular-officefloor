package net.officefloor.hq.app.person;

/**
 * Body of an add or edit of a person: a name, a grade (A, B or C) and the date the grade is given
 * from (yyyy-mm-dd; blank: the sheet's today) and their own terms (whole days; blank: none) and a contact (blank: none) and tags (comma separated; blank: none) and the date their terms are given from (yyyy-mm-dd; blank: from the beginning of time). An edit carries the version of the person the editor
 * loaded; it is refused when the person has been saved since.
 */
public record PersonRequest(String name, String grade, String gradeFrom, Long version, String terms, String contact, String tags,
        String termsFrom) {

    public PersonRequest(String name, String grade, String gradeFrom, Long version, String terms, String contact, String tags) {
        this(name, grade, gradeFrom, version, terms, contact, tags, null);
    }

    public PersonRequest(String name, String grade, String gradeFrom, Long version, String terms, String contact) {
        this(name, grade, gradeFrom, version, terms, contact, null);
    }
}
