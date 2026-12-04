package net.officefloor.hq.app.person;

import java.time.LocalDate;

/**
 * A person on a sheet: a name and a grade (A, B or C), at a version bumped on every edit, with how many
 * statements they have had, the last one's due-total in cents (null when n/a or none) and its date (null when none),
 * and the date they are retired from (null when not retired; set means retired at once, whatever the date).
 */
public record Person(long id, String sheetId, String name, String grade, long version,
        int statementCount, Long statedTotalCents, LocalDate statementDate, LocalDate retiredFrom) {

    /** A person who has had no statement and is not retired. */
    public Person(long id, String sheetId, String name, String grade, long version) {
        this(id, sheetId, name, grade, version, 0, null, null, null);
    }

    /** The same person with another name, grade and version. */
    public Person edited(String nextName, String nextGrade, long nextVersion) {
        return new Person(id, sheetId, nextName, nextGrade, nextVersion, statementCount, statedTotalCents, statementDate,
                retiredFrom);
    }

    /** Whether the person is retired: a retirement date is set, whatever it is. */
    public boolean retired() {
        return retiredFrom != null;
    }

    /** Whether a claim on this date is refused because it falls after the person's retirement date. */
    public boolean retiredBefore(LocalDate date) {
        return retiredFrom != null && date.isAfter(retiredFrom);
    }
}
