package net.officefloor.hq.app.person;

import net.officefloor.hq.app.claim.Claim;

/**
 * A person as the screen shows it, with the version an edit must send back, their statement count, the
 * last statement's due-total ("" when none, "n/a" when it had none), its date ("" when none), whether
 * they are retired and the date they are retired from ("" when not), whether they have any hold and each hold
 * (from, to; "" to when open-ended), and the ids of
 * their patrons; {@code grade} is the grade in force on the sheet's today and {@code grades} every grade
 * recorded for them, oldest first, each with its from-date ("" from the beginning of time); {@code watched} whether
 * the signed-in user watches them; {@code clashing} whether their name or an alias is already used on another sheet
 * of the sheet's tree; {@code origin} the sheet they were transferred from ("" when never transferred);
 * {@code pastRetirements} each past retirement (from, to the day unretired), in the order they ended; {@code tags} their
 * tags, sorted, comma separated without spaces ("" when none); {@code snapshots} their snapshot lines
 * ("<day left> <due-total>"), oldest first; {@code statementLines} their statements still standing
 * ("<statement date> <due-total>"), in the order taken (by the sheet's today each was taken on); {@code flag} the
 * reason of their flag in force on the sheet's today ("" when none); {@code approver} the user who may approve
 * or reject their PENDING claims as a steward may ("" when none).
 */
public record PersonResponse(String id, String name, String grade, long version, int statementCount,
        String statedTotal, String statementDate, boolean retired, String retiredFrom, boolean held,
        java.util.List<HoldResponse> holds,
        java.util.List<String> patrons, java.util.List<GradeResponse> grades, boolean watched, String terms, String contact,
        java.util.List<String> aliases, boolean clashing, String origin, java.util.List<HoldResponse> pastRetirements, String tags,
        java.util.List<String> snapshots, java.util.List<String> statementLines, String flag, String approver) {

    /** This person with the reason of their flag in force on the sheet's today ("" when none). */
    public PersonResponse withFlag(String reason) {
        return new PersonResponse(id, name, grade, version, statementCount, statedTotal, statementDate, retired,
                retiredFrom, held, holds, patrons, grades, watched, terms, contact, aliases, clashing, origin,
                pastRetirements, tags, snapshots, statementLines, reason == null ? "" : reason, approver);
    }

    /** This person with their approver ("" when none). */
    public PersonResponse withApprover(String user) {
        return new PersonResponse(id, name, grade, version, statementCount, statedTotal, statementDate, retired,
                retiredFrom, held, holds, patrons, grades, watched, terms, contact, aliases, clashing, origin,
                pastRetirements, tags, snapshots, statementLines, flag, user == null ? "" : user);
    }

    /** One of a person's grades and the date it is in force from ("" from the beginning of time). */
    public record GradeResponse(String grade, String from) {
    }

    /** One of a person's holds: its from-date and its to-date ("" when open-ended). */
    public record HoldResponse(String from, String to) {
    }

    public static PersonResponse from(Person p) {
        return from(p, false);
    }

    /** The person as the screen shows it, with whether the signed-in user watches them. */
    public static PersonResponse from(Person p, boolean watched) {
        return from(p, watched, false);
    }

    /** Whether the person's name or any alias is among these case-folded names (those used elsewhere in the tree). */
    public static boolean clashes(Person p, java.util.Set<String> treeNames) {
        if (treeNames.contains(p.name().trim().toLowerCase(java.util.Locale.ROOT))) return true;
        for (String alias : p.aliases()) {
            if (treeNames.contains(alias.trim().toLowerCase(java.util.Locale.ROOT))) return true;
        }
        return false;
    }

    /** The person as the screen shows it, with whether the signed-in user watches them and whether they clash. */
    public static PersonResponse from(Person p, boolean watched, boolean clashing) {
        return new PersonResponse(String.valueOf(p.id()), p.name(), p.grade(), p.version(), p.statementCount(),
                p.statementCount() == 0 ? "" : p.statedTotalCents() == null ? "n/a" : Claim.money(p.statedTotalCents()),
                p.statementDate() == null ? "" : p.statementDate().toString(),
                p.retired(), p.retiredFrom() == null ? "" : p.retiredFrom().toString(), p.held(),
                p.holds().stream().map(h -> new HoldResponse(h.from().toString(), h.to() == null ? "" : h.to().toString()))
                        .toList(),
                p.patronIds().stream().map(String::valueOf).toList(),
                p.grades().stream().map(g -> new GradeResponse(g.grade(), g.from() == null ? "" : g.from().toString()))
                        .toList(),
                watched, p.terms() == null ? "" : String.valueOf(p.terms()),
                p.contact() == null ? "" : p.contact(), p.aliases(), clashing,
                p.originSheetId() == null ? "" : p.originSheetId(),
                p.pastRetirements().stream().map(r -> new HoldResponse(r.from().toString(), r.to().toString())).toList(),
                p.tags() == null ? "" : p.tags(),
                p.snapshots() == null ? java.util.List.of() : p.snapshots(),
                p.statementLines() == null ? java.util.List.of() : p.statementLines(), "", "");
    }
}
