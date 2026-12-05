package net.officefloor.hq.app.person;

import net.officefloor.hq.app.claim.Claim;

/**
 * A person as the screen shows it, with the version an edit must send back, their statement count, the
 * last statement's due-total ("" when none, "n/a" when it had none), its date ("" when none), whether
 * they are retired and the date they are retired from ("" when not), whether they are on hold, and the ids of
 * their patrons.
 */
public record PersonResponse(String id, String name, String grade, long version, int statementCount,
        String statedTotal, String statementDate, boolean retired, String retiredFrom, boolean held,
        java.util.List<String> patrons) {
    public static PersonResponse from(Person p) {
        return new PersonResponse(String.valueOf(p.id()), p.name(), p.grade(), p.version(), p.statementCount(),
                p.statementCount() == 0 ? "" : p.statedTotalCents() == null ? "n/a" : Claim.money(p.statedTotalCents()),
                p.statementDate() == null ? "" : p.statementDate().toString(),
                p.retired(), p.retiredFrom() == null ? "" : p.retiredFrom().toString(), p.held(),
                p.patronIds().stream().map(String::valueOf).toList());
    }
}
