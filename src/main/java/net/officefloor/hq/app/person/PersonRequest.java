package net.officefloor.hq.app.person;

/**
 * Body of an add or edit of a person: the signed-in user and the person's values. An edit also
 * carries the version of the person its editor loaded. gradeFrom is the date the grade is recorded
 * from (yyyy-mm-dd; blank for the sheet's today). terms is the person's own terms in whole days (blank for none). termsFrom is the date the terms are recorded from (yyyy-mm-dd; blank or null for the beginning of time). contact is the person's contact (trimmed and lower-cased once checked; blank for none). tags are comma separated (once checked: trimmed, lower-cased, repeats dropped, sorted and comma separated; blank for none; null leaves them as they are).
 */
public record PersonRequest(String user, String name, String grade, Long version, String gradeFrom, String terms, String contact,
        String tags, String termsFrom) {

    /** A request whose terms, if any, are from the beginning of time (no terms from-date). */
    public PersonRequest(String user, String name, String grade, Long version, String gradeFrom, String terms, String contact,
            String tags) {
        this(user, name, grade, version, gradeFrom, terms, contact, tags, null);
    }

    /** A request that leaves the tags as they are (null). */
    public PersonRequest(String user, String name, String grade, Long version, String gradeFrom, String terms, String contact) {
        this(user, name, grade, version, gradeFrom, terms, contact, null);
    }
}
