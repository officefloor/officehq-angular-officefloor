package net.officefloor.hq.app.person;

import java.util.List;

/** A person as the screen receives it: the grade in force on the sheet's today and every grade recorded; with their statement count, and the last statement's due-total
 * ("" when none, "n/a" when there was no figure) and date ("" when none); their own terms in days ("" when none). */
public record PersonResponse(String id, String name, String grade, long version, int statementCount,
        String statedTotal, String statementDate, boolean retired, String retiredFrom, boolean held, List<String> patronIds,
        List<GradeFromResponse> grades, List<HoldResponse> holds, String terms, String contact, List<String> aliases) {
    /** A grade the person holds from a date (yyyy-mm-dd; null: from the beginning of time). */
    public record GradeFromResponse(String grade, String from) {
    }

    /** A hold on the person from a date to a date (yyyy-mm-dd; from null: from the beginning of time; to null: no end). */
    public record HoldResponse(String from, String to) {
    }

    public static PersonResponse from(Person p) {
        return new PersonResponse(Long.toString(p.id()), p.name(), p.grade(), p.version(), p.statementCount(),
                p.statementCount() == 0 ? "" : p.statedTotal() == null ? "n/a" : p.statedTotal().setScale(2).toPlainString(),
                p.statementDate() == null ? "" : p.statementDate().toString(),
                p.retired(), p.retiredFrom() == null ? "" : p.retiredFrom().toString(), p.held(),
                p.patronIds().stream().map(String::valueOf).toList(),
                p.grades().stream().map(g -> new GradeFromResponse(g.grade(), g.from() == null ? null : g.from().toString())).toList(),
                p.holds().stream().map(h -> new HoldResponse(h.from() == null ? null : h.from().toString(),
                        h.to() == null ? null : h.to().toString())).toList(),
                p.terms() == null ? "" : p.terms().toString(),
                p.contact() == null ? "" : p.contact(),
                p.aliases());
    }
}
