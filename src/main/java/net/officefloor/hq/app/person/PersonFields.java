package net.officefloor.hq.app.person;

/**
 * A person's fields once validated: a non-blank name and a grade of A, B or C, the date the grade
 * is given from (null: blank, the sheet's today), and for an edit the version the editor loaded
 * (null when not given), and their own terms (whole days; null: none), and their contact (trimmed, lower-cased; null: none), and their tags (sorted, comma separated; null: none), and the date their terms are given from (null: from the beginning of time).
 */
public record PersonFields(String name, String grade, java.time.LocalDate gradeFrom, Long version,
        Integer terms, String contact, String tags, java.time.LocalDate termsFrom) {

    public PersonFields(String name, String grade, java.time.LocalDate gradeFrom, Long version, Integer terms, String contact, String tags) {
        this(name, grade, gradeFrom, version, terms, contact, tags, null);
    }

    public PersonFields(String name, String grade, java.time.LocalDate gradeFrom, Long version, Integer terms, String contact) {
        this(name, grade, gradeFrom, version, terms, contact, null);
    }

    /** Each of these tags (none when null). */
    public java.util.List<String> tagList() {
        return tags == null ? java.util.List.of() : java.util.List.of(tags.split(","));
    }

    public PersonFields(String name, String grade, Long version) {
        this(name, grade, null, version, null, null, null);
    }
}
