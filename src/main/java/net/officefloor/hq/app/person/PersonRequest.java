package net.officefloor.hq.app.person;

/**
 * The body of an add or an edit of a person. On an edit, {@code version} is the version of the
 * person the form loaded; the edit is refused when the person has been saved since. {@code gradeFrom}
 * (yyyy-mm-dd; blank: the sheet's today) is the date an edit's grade is in force from.
 */
public record PersonRequest(String name, String grade, Long version, String gradeFrom, String terms) {
    /** The terms in days, or null when blank. */
    public Integer termsDays() {
        return terms == null || terms.isBlank() ? null : Integer.valueOf(terms.trim());
    }
}
