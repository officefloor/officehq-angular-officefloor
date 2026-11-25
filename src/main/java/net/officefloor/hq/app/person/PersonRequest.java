package net.officefloor.hq.app.person;

/** The body of an add or edit of a person: the name, the grade and who makes the change; an edit
 *  also carries the version of the person its editor loaded; the grade's from-date (yyyy-mm-dd;
 *  blank for the sheet's today) and the person's own terms in days (blank for none) and their contact (blank for none) and their tags, comma separated (blank for none). */
public record PersonRequest(String name, String grade, String user, Long version, String gradeFrom, String terms,
        String contact, String tags) {
}
