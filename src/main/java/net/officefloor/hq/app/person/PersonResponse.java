package net.officefloor.hq.app.person;

import net.officefloor.hq.app.claim.Claim;

/**
 * A person as the screen shows it, with the version an edit must send back, their statement count, the
 * last statement's due-total ("" when none, "n/a" when it had none), its date ("" when none), whether
 * they are retired and the date they are retired from ("" when not), whether they have any hold and each hold
 * (from, to; "" to when open-ended), and the ids of
 * their patrons; {@code grade} is the grade in force on the sheet's today and {@code grades} every grade
 * recorded for them, oldest first, each with its from-date ("" from the beginning of time); {@code watched} whether
 * the signed-in user watches them.
 */
public record PersonResponse(String id, String name, String grade, long version, int statementCount,
        String statedTotal, String statementDate, boolean retired, String retiredFrom, boolean held,
        java.util.List<HoldResponse> holds,
        java.util.List<String> patrons, java.util.List<GradeResponse> grades, boolean watched, String terms, String contact,
        java.util.List<String> aliases) {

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
                p.contact() == null ? "" : p.contact(), p.aliases());
    }
}
