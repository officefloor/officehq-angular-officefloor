package net.officefloor.hq.app.sheet;

/** A person's own terms as validated text: blank for none, else a whole number of days. */
public final class PersonTerms {
    private PersonTerms() {
    }

    /** The terms in days, null when blank. */
    public static Integer of(String terms) {
        return terms == null || terms.isBlank() ? null : Integer.valueOf(terms.trim());
    }
}
