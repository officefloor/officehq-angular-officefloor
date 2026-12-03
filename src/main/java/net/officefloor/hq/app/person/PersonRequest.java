package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of an add or edit of a person: the signed-in user, the name, the grade (one of the sheet's grades) and the
 * date (yyyy-mm-dd) the grade applies from; blank or null takes the sheet's today. An add records
 * its grade from the beginning of time whatever the from-date. An edit also gives the version of
 * the person its editor loaded; terms are the person's own terms in whole days, blank or null for none; the save is refused when the stored person has moved on since. The contact is stored trimmed and
 * lower-cased; blank or null for none. The tags are comma separated, each trimmed and lower-cased, repeats dropped,
 * stored sorted ("a,b"); blank or null for none. The terms from-date (yyyy-mm-dd) dates an edit's terms: they are
 * recorded from that date, keeping those recorded from other dates; blank or null records them from the beginning of
 * time. An add records its terms from the beginning of time whatever the terms from-date.
 */
public record PersonRequest(@NotBlank String user, String name, String grade, Long version, String gradeFrom, String terms, String contact, String tags,
        String termsFrom) {

    /** A request with no terms from-date. */
    public PersonRequest(String user, String name, String grade, Long version, String gradeFrom, String terms, String contact, String tags) {
        this(user, name, grade, version, gradeFrom, terms, contact, tags, null);
    }
}
