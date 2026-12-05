package net.officefloor.hq.app.person;

/**
 * The body of an add or an edit of a person. On an edit, {@code version} is the version of the
 * person the form loaded; the edit is refused when the person has been saved since. {@code gradeFrom}
 * (yyyy-mm-dd; blank: the sheet's today) is the date an edit's grade is in force from. {@code contact}
 * is trimmed and lower-cased; blank is none. {@code tags} are comma separated, each trimmed and lower-cased,
 * repeats dropped; blank is none (null on an edit: left as they are). {@code termsFrom} (yyyy-mm-dd; blank: from
 * the beginning of time) is the date the terms are in force from.
 */
public record PersonRequest(String name, String grade, Long version, String gradeFrom, String terms, String contact, String tags,
        String termsFrom) {
    /** The terms in days, or null when blank. */
    public Integer termsDays() {
        return terms == null || terms.isBlank() ? null : Integer.valueOf(terms.trim());
    }

    /** The terms' from-date, or null when blank (from the beginning of time). */
    public java.time.LocalDate termsFromDate() {
        return termsFrom == null || termsFrom.isBlank() ? null : java.time.LocalDate.parse(termsFrom.trim());
    }

    /** The tags as stored (trimmed, lower-cased, repeats dropped, sorted, comma separated), or null when none. */
    public String tagsValue() {
        return tags == null ? null : net.officefloor.hq.app.claim.ClaimFieldsCheck.tags(tags);
    }

    /** The contact, trimmed and lower-cased, or null when blank. */
    public String contactValue() {
        return contact == null || contact.isBlank() ? null : contact.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
