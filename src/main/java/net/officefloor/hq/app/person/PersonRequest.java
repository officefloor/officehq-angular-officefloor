package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of an add or edit of a person: the signed-in user, the name, the grade (A, B or C) and the
 * date (yyyy-mm-dd) the grade applies from; blank or null takes the sheet's today. An add records
 * its grade from the beginning of time whatever the from-date. An edit also gives the version of
 * the person its editor loaded; terms are the person's own terms in whole days, blank or null for none; the save is refused when the stored person has moved on since. The contact is stored trimmed and
 * lower-cased; blank or null for none. The tags are comma separated, each trimmed and lower-cased, repeats dropped,
 * stored sorted ("a,b"); blank or null for none.
 */
public record PersonRequest(@NotBlank String user, String name, String grade, Long version, String gradeFrom, String terms, String contact, String tags) {
}
