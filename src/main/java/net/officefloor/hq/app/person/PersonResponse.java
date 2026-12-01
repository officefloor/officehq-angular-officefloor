package net.officefloor.hq.app.person;

/**
 * A person as the screen shows it, with the version an edit of it must name, how many statements
 * have been taken of them, the last statement's due-total and date (null before the first), and the
 * date they are retired from (null when not retired), and whether they have any hold. {@code grade} is
 * the grade in force on the sheet's today; {@code grades} every grade recorded, the one from the
 * start first, then by from-date; {@code holds} every hold, in the order they were added;
 * {@code terms} the person's own terms in days (null: none); {@code contact} their contact (null: none);
 * {@code aliases} the other names they go by, sorted as names are compared; {@code clashing} whether their name
 * or an alias is already a name or alias on another sheet of the sheet's tree (its ancestors and descendants);
 * {@code originSheet} the sheet they were transferred from (null: never transferred); {@code retirements} their
 * past retirements (each ended by unretiring them), in the order they ended; {@code tags} their tags, sorted and
 * comma separated ("a,b"; null: none); {@code snapshots} their snapshot lines ("<day left> <due-total>"), one per
 * SNAPSHOT written for them, oldest first; {@code statements} their statement lines ("<statement date> <due-total>"),
 * one per statement still standing (including those a merge or transfer brought over), by date, oldest first;
 * {@code flag} the reason of their flag while the sheet's today is on or before its until-date (null: none in force);
 * {@code approver} the user who may approve or reject their PENDING claims as a steward may (null: none).
 */
public record PersonResponse(long id, String name, String grade, long version, int statementCount,
        String statedTotal, String statementDate, String retiredFrom, boolean held, java.util.List<GradeFrom> grades,
        java.util.List<HoldFrom> holds, Integer terms, String contact,
        java.util.List<String> aliases, boolean clashing, String originSheet,
        java.util.List<PastRetirement> retirements, String tags, java.util.List<String> snapshots,
        java.util.List<String> statements, String flag, String approver) {

    /** This person with these recorded grades and holds. */
    public PersonResponse with(java.util.List<GradeFrom> grades, java.util.List<HoldFrom> holds) {
        return new PersonResponse(id, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom,
                !holds.isEmpty(), grades, holds, terms, contact, aliases, clashing, originSheet, retirements, tags, snapshots, statements, flag, approver);
    }

    /** This person with these aliases. */
    public PersonResponse withAliases(java.util.List<String> aliases) {
        return new PersonResponse(id, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom,
                held, grades, holds, terms, contact, aliases, clashing, originSheet, retirements, tags, snapshots, statements, flag, approver);
    }

    /** This person, clashing or not with a name or alias elsewhere in the sheet's tree. */
    public PersonResponse withClashing(boolean clashing) {
        return new PersonResponse(id, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom,
                held, grades, holds, terms, contact, aliases, clashing, originSheet, retirements, tags, snapshots, statements, flag, approver);
    }

    /** This person with these past retirements. */
    public PersonResponse withRetirements(java.util.List<PastRetirement> retirements) {
        return new PersonResponse(id, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom,
                held, grades, holds, terms, contact, aliases, clashing, originSheet, retirements, tags, snapshots, statements, flag, approver);
    }

    /** This person with these snapshot lines. */
    public PersonResponse withSnapshots(java.util.List<String> snapshots) {
        return new PersonResponse(id, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom,
                held, grades, holds, terms, contact, aliases, clashing, originSheet, retirements, tags, snapshots, statements, flag, approver);
    }

    /** This person with these statement lines. */
    public PersonResponse withStatements(java.util.List<String> statements) {
        return new PersonResponse(id, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom,
                held, grades, holds, terms, contact, aliases, clashing, originSheet, retirements, tags, snapshots, statements, flag, approver);
    }

    /**
     * The holds that keep this person's open, unbound claims out of the live totals on the sheet's today
     * (yyyy-mm-dd): none while they are not retired (their own holds count in every total, and only take their cut
     * in the pools), and once today has reached their retirement date, one over every date.
     */
    public java.util.List<HoldFrom> liveHolds(String today) {
        if (retiredFrom == null || today == null || today.compareTo(retiredFrom) < 0) {
            return java.util.List.of();
        }
        return java.util.List.of(new HoldFrom(null, null));
    }
}
