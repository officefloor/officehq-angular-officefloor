package net.officefloor.hq.app.person;

import java.util.List;

/** A person as the screen receives it: with their statement count, and the last statement's due-total
 * ("" when none, "n/a" when there was no figure) and date ("" when none). */
public record PersonResponse(String id, String name, String grade, long version, int statementCount,
        String statedTotal, String statementDate, boolean retired, String retiredFrom, boolean held, List<String> patronIds) {
    public static PersonResponse from(Person p) {
        return new PersonResponse(Long.toString(p.id()), p.name(), p.grade(), p.version(), p.statementCount(),
                p.statementCount() == 0 ? "" : p.statedTotal() == null ? "n/a" : p.statedTotal().setScale(2).toPlainString(),
                p.statementDate() == null ? "" : p.statementDate().toString(),
                p.retired(), p.retiredFrom() == null ? "" : p.retiredFrom().toString(), p.held(),
                p.patronIds().stream().map(String::valueOf).toList());
    }
}
