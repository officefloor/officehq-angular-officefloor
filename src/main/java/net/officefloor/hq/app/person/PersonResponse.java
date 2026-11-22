package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** A person as the screen receives it: the grade in force on the sheet's today and every grade recorded; with their statement count, and the last statement's due-total
 * ("" when none, "n/a" when there was no figure) and date ("" when none); their own terms in days ("" when none);
 * {@code origin}: the sheet a transferred person came from ("" for anyone else);
 * {@code tags}: their tags, sorted and comma-and-space separated ("" when none);
 * {@code snapshots}: one line per SNAPSHOT written for them, oldest first, as "<the day being left> <due-total>";
 * {@code approver}: the user named as their approver ("" when none);
 * {@code flag}: the reason of the flag in force on the sheet's today ("" when none);
 * {@code statementLines}: one line per statement still standing, oldest first by date, as "<statement date> <due-total>". */
public record PersonResponse(String id, String name, String grade, long version, int statementCount,
        String statedTotal, String statementDate, boolean retired, String retiredFrom, boolean held, List<String> patronIds,
        List<String> patronShares, List<GradeFromResponse> grades, List<HoldResponse> holds, String terms, String contact, List<String> aliases, boolean clashing, String origin,
        List<RetirementResponse> pastRetirements, String tags, List<String> snapshots, List<String> statementLines,
        String flag, String approver) {
    /** A past retirement from a date to the day the person was unretired (yyyy-mm-dd). */
    public record RetirementResponse(String from, String to) {
    }

    /** A grade the person holds from a date (yyyy-mm-dd; null: from the beginning of time). */
    public record GradeFromResponse(String grade, String from) {
    }

    /** A hold on the person from a date to a date (yyyy-mm-dd; from null: from the beginning of time; to null: no end). */
    public record HoldResponse(String from, String to) {
    }

    /** The person, not clashing with the other sheets of the tree. */
    public static PersonResponse from(Person p) {
        return from(p, false);
    }

    /** The person, with whether their name or an alias is used on another sheet of the sheet's tree. */
    public static PersonResponse from(Person p, NameTree tree) {
        return from(p, NameTree.clashing(p, tree.usedElsewhere(p.sheetId())));
    }

    public static PersonResponse from(Person p, boolean clashing) {
        return new PersonResponse(Long.toString(p.id()), p.name(), p.grade(), p.version(), p.statementCount(),
                p.statementCount() == 0 ? "" : p.statedTotal() == null ? "n/a" : p.statedTotal().setScale(2).toPlainString(),
                p.statementDate() == null ? "" : p.statementDate().toString(),
                p.retired(), p.retiredFrom() == null ? "" : p.retiredFrom().toString(), p.held(),
                p.patronIds().stream().map(String::valueOf).toList(),
                shares(p.patronIds().size()),
                p.grades().stream().map(g -> new GradeFromResponse(g.grade(), g.from() == null ? null : g.from().toString())).toList(),
                p.holds().stream().map(h -> new HoldResponse(h.from() == null ? null : h.from().toString(),
                        h.to() == null ? null : h.to().toString())).toList(),
                p.terms() == null ? "" : p.terms().toString(),
                p.contact() == null ? "" : p.contact(),
                p.aliases(), clashing, p.origin() == null ? "" : p.origin(),
                p.pastRetirements().stream().map(r -> new RetirementResponse(r.from().toString(), r.to().toString())).toList(),
                p.tags() == null ? "" : p.tags().replace(",", ", "), p.snapshots(), p.statementLines(),
                p.flagShown() == null ? "" : p.flagShown(),
                p.approver() == null ? "" : p.approver());
    }

    /**
     * The patrons' shares, in the order they were named: 100.00 split equally, each rounded half to even to two
     * decimals, with the remainder (100.00 less the shares added up) given to the first-named.
     */
    static List<String> shares(int n) {
        if (n == 0) return List.of();
        BigDecimal whole = new BigDecimal("100.00");
        BigDecimal each = whole.divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_EVEN);
        BigDecimal first = whole.subtract(each.multiply(BigDecimal.valueOf(n - 1)));
        List<String> out = new ArrayList<>();
        out.add(first.toPlainString());
        for (int i = 1; i < n; i++) out.add(each.toPlainString());
        return out;
    }
}
