package net.officefloor.hq.app.person;

import java.time.LocalDate;

/**
 * A person on a sheet: a name and a grade (A, B or C), at a version bumped on every edit, with how many
 * statements they have had, the last one's due-total in cents (null when n/a or none) and its date (null when none).
 */
public record Person(long id, String sheetId, String name, String grade, long version,
        int statementCount, Long statedTotalCents, LocalDate statementDate) {

    /** A person who has had no statement. */
    public Person(long id, String sheetId, String name, String grade, long version) {
        this(id, sheetId, name, grade, version, 0, null, null);
    }

    /** The same person with another name, grade and version. */
    public Person edited(String nextName, String nextGrade, long nextVersion) {
        return new Person(id, sheetId, nextName, nextGrade, nextVersion, statementCount, statedTotalCents, statementDate);
    }
}
