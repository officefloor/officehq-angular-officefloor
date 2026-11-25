package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;

/** A validated person body: trimmed name, grade, user and the grade's from-date (null when blank) own terms in days (null when blank) and contact (trimmed, lower-cased; null when blank) and the terms' from-date (null when blank: from the beginning of time) and tags (trimmed, lower-cased, without repeats, sorted and comma joined; null when none). */
public record PersonInput(String name, String grade, String user, LocalDate gradeFrom, Integer terms, String contact,
        String tags, LocalDate termsFrom) {

    public PersonInput(String name, String grade, String user, LocalDate gradeFrom, Integer terms, String contact,
            String tags) {
        this(name, grade, user, gradeFrom, terms, contact, tags, null);
    }

    private static final Set<String> GRADES = Set.of("A", "B", "C");

    /** Validate the body, refusing an empty name, an unknown grade, a from-date that is not a date
     *  or no signed-in user. */
    public static PersonInput of(PersonRequest request) throws InvalidPersonException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String from = request == null || request.gradeFrom() == null ? "" : request.gradeFrom().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (name.isEmpty()) throw new InvalidPersonException("Enter a name.");
        if (name.length() > 200) throw new InvalidPersonException("The name is too long.");
        if (!GRADES.contains(grade)) throw new InvalidPersonException("Choose a grade: A, B or C.");
        LocalDate gradeFrom = null;
        if (!from.isEmpty()) {
            try {
                gradeFrom = LocalDate.parse(from);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("Enter the grade's from-date as yyyy-mm-dd.");
            }
        }
        String t = request == null || request.terms() == null ? "" : request.terms().trim();
        Integer terms = null;
        if (!t.isEmpty()) {
            if (!t.matches("\\d{1,5}")) throw new InvalidPersonException("Enter the terms as a whole number of days.");
            terms = Integer.valueOf(t);
        }
        String tf = request == null || request.termsFrom() == null ? "" : request.termsFrom().trim();
        LocalDate termsFrom = null;
        if (!tf.isEmpty()) {
            try {
                termsFrom = LocalDate.parse(tf);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("Enter the terms' from-date as yyyy-mm-dd.");
            }
        }
        String c = request == null || request.contact() == null ? "" : request.contact().trim().toLowerCase(java.util.Locale.ROOT);
        if (c.length() > 200) throw new InvalidPersonException("The contact is too long.");
        String tags = tags(request == null ? null : request.tags());
        if (tags != null && tags.length() > 1000) throw new InvalidPersonException("The tags are too long.");
        return new PersonInput(name, grade, user, gradeFrom, terms, c.isEmpty() ? null : c, tags, termsFrom);
    }

    /** Comma separated tags, each trimmed and lower-cased, repeats and blanks dropped, sorted and
     *  comma joined; null when there are none. */
    static String tags(String raw) throws InvalidPersonException {
        if (raw == null || raw.isBlank()) return null;
        java.util.TreeSet<String> out = new java.util.TreeSet<>();
        for (String t : raw.split(",")) {
            String tag = t.trim().toLowerCase(java.util.Locale.ROOT);
            if (tag.isEmpty()) continue;
            if (tag.length() > 100) throw new InvalidPersonException("A tag is too long.");
            out.add(tag);
        }
        return out.isEmpty() ? null : String.join(",", out);
    }

    /** The tags as stored ("a,b"; null for none). */
    public static String stored(java.util.List<String> tags) {
        return tags == null || tags.isEmpty() ? null : String.join(",", tags);
    }
}
