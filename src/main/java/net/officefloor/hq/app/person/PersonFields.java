package net.officefloor.hq.app.person;

/**
 * A person's fields once validated: a non-blank name and a grade of A, B or C, the date the grade
 * is given from (null: blank, the sheet's today), and for an edit the version the editor loaded
 * (null when not given).
 */
public record PersonFields(String name, String grade, java.time.LocalDate gradeFrom, Long version) {

    public PersonFields(String name, String grade, Long version) {
        this(name, grade, null, version);
    }
}
