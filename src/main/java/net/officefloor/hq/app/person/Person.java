package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** A person as stored on a sheet: how many statements were taken, and the last one's due-total (null: n/a or none) and date (null: none). */
/** {@code grade}: the grade in force on the sheet's today; {@code grades}: every grade recorded, each from its date. */
/** {@code holds}: their holds, oldest first; their OPEN claims dated within one (and not bound by a statement) count in no live total. */
/** {@code patronIds}: the ids of the people on the sheet named as their patrons. */
/** {@code terms}: their own terms in days (null: none, so their grade's or the sheet's apply). */
/** {@code aliases}: their aliases, trimmed, sorted as names are compared. */
/** {@code contact}: their contact, trimmed and lower-cased (null: none). */
/** {@code retiredFrom}: null when not retired; a person with one set counts as retired at once. */
/** {@code pastRetirements}: their retirements ended by unretiring them, oldest first. */
/** {@code snapshots}: one line per SNAPSHOT written for them, oldest first, as "<the day being left> <due-total>". */
/** {@code approver}: the user who may approve or reject their PENDING claims as a steward may (null: none). */
/** {@code statementLines}: one line per statement still standing (merged and transferred ones too), in the order taken, as "<statement date> <due-total>". */
public record Person(long id, String sheetId, String name, String grade, long version, int statementCount,
        BigDecimal statedTotal, LocalDate statementDate, LocalDate retiredFrom, List<HoldSpan> holds, List<Long> patronIds,
        List<GradeFrom> grades, Integer terms, String contact, List<String> aliases, String origin,
        List<RetirementSpan> pastRetirements, String tags, List<String> snapshots, List<String> statementLines,
        List<TermsFrom> termsHistory, String flagShown, String approver) {
    /** A person not flagged on the sheet's today ({@code flagShown}: the reason of a flag in force on it; null: none). */
    public Person(long id, String sheetId, String name, String grade, long version, int statementCount,
            BigDecimal statedTotal, LocalDate statementDate, LocalDate retiredFrom, List<HoldSpan> holds, List<Long> patronIds,
            List<GradeFrom> grades, Integer terms, String contact, List<String> aliases, String origin,
            List<RetirementSpan> pastRetirements, String tags, List<String> snapshots, List<String> statementLines,
            List<TermsFrom> termsHistory) {
        this(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds, patronIds,
                grades, terms, contact, aliases, origin, pastRetirements, tags, snapshots, statementLines, termsHistory, null, null);
    }

    /** The person with the reason of the flag in force on the sheet's today (null: none). */
    public Person withFlagShown(String reason) {
        return new Person(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds,
                patronIds, grades, terms, contact, aliases, origin, pastRetirements, tags, snapshots, statementLines, termsHistory, reason, approver);
    }

    /** The person with the user named as their approver (null: none). */
    public Person withApprover(String user) {
        return new Person(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds,
                patronIds, grades, terms, contact, aliases, origin, pastRetirements, tags, snapshots, statementLines, termsHistory, flagShown, user);
    }

    /** Whether a flag is in force on the sheet's today. */
    public boolean flagged() {
        return flagShown != null;
    }

    /** A person without a terms history (their terms, those in force on the sheet's today, apply on every date). */
    public Person(long id, String sheetId, String name, String grade, long version, int statementCount,
            BigDecimal statedTotal, LocalDate statementDate, LocalDate retiredFrom, List<HoldSpan> holds, List<Long> patronIds,
            List<GradeFrom> grades, Integer terms, String contact, List<String> aliases, String origin,
            List<RetirementSpan> pastRetirements, String tags, List<String> snapshots, List<String> statementLines) {
        this(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds, patronIds,
                grades, terms, contact, aliases, origin, pastRetirements, tags, snapshots, statementLines, List.of());
    }

    /** The person with this terms history (the one without a from-date applying from the beginning of time). */
    public Person withTermsHistory(List<TermsFrom> list) {
        return new Person(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds,
                patronIds, grades, terms, contact, aliases, origin, pastRetirements, tags, snapshots, statementLines, List.copyOf(list), flagShown, approver);
    }

    /** Their own terms in force on a date: those with the latest from-date on or before it (null: none in force). */
    public Integer termsOn(LocalDate date) {
        if (termsHistory.isEmpty()) return terms;
        TermsFrom best = null;
        for (TermsFrom t : termsHistory) {
            if (t.from() != null && date != null && t.from().isAfter(date)) continue;
            if (best == null || (best.from() != null ? t.from() != null && t.from().isAfter(best.from()) : t.from() != null)) {
                best = t;
            }
        }
        return best == null ? null : best.terms();
    }

    /** A person without statement lines. */
    public Person(long id, String sheetId, String name, String grade, long version, int statementCount,
            BigDecimal statedTotal, LocalDate statementDate, LocalDate retiredFrom, List<HoldSpan> holds, List<Long> patronIds,
            List<GradeFrom> grades, Integer terms, String contact, List<String> aliases, String origin,
            List<RetirementSpan> pastRetirements, String tags, List<String> snapshots) {
        this(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds, patronIds,
                grades, terms, contact, aliases, origin, pastRetirements, tags, snapshots, List.of());
    }

    /** The person with these statement lines, oldest first. */
    public Person withStatementLines(List<String> list) {
        return new Person(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds,
                patronIds, grades, terms, contact, aliases, origin, pastRetirements, tags, snapshots, List.copyOf(list), termsHistory, flagShown, approver);
    }

    /** A person without snapshot lines. */
    public Person(long id, String sheetId, String name, String grade, long version, int statementCount,
            BigDecimal statedTotal, LocalDate statementDate, LocalDate retiredFrom, List<HoldSpan> holds, List<Long> patronIds,
            List<GradeFrom> grades, Integer terms, String contact, List<String> aliases, String origin,
            List<RetirementSpan> pastRetirements, String tags) {
        this(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds, patronIds,
                grades, terms, contact, aliases, origin, pastRetirements, tags, List.of());
    }

    /** The person with these snapshot lines, oldest first. */
    public Person withSnapshots(List<String> list) {
        return new Person(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds,
                patronIds, grades, terms, contact, aliases, origin, pastRetirements, tags, List.copyOf(list), statementLines, termsHistory, flagShown, approver);
    }

    /** A person without tags ({@code tags}: sorted and comma separated; null: none). */
    public Person(long id, String sheetId, String name, String grade, long version, int statementCount,
            BigDecimal statedTotal, LocalDate statementDate, LocalDate retiredFrom, List<HoldSpan> holds, List<Long> patronIds,
            List<GradeFrom> grades, Integer terms, String contact, List<String> aliases, String origin,
            List<RetirementSpan> pastRetirements) {
        this(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds, patronIds,
                grades, terms, contact, aliases, origin, pastRetirements, null);
    }

    /** The person with these tags (sorted and comma separated; null: none). */
    public Person withTags(String list) {
        return new Person(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds,
                patronIds, grades, terms, contact, aliases, origin, pastRetirements, list, snapshots, statementLines, termsHistory, flagShown, approver);
    }

    /** A person with no past retirements. */
    public Person(long id, String sheetId, String name, String grade, long version, int statementCount,
            BigDecimal statedTotal, LocalDate statementDate, LocalDate retiredFrom, List<HoldSpan> holds, List<Long> patronIds,
            List<GradeFrom> grades, Integer terms, String contact, List<String> aliases, String origin) {
        this(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds, patronIds,
                grades, terms, contact, aliases, origin, List.of());
    }

    /** The person with these past retirements, oldest first. */
    public Person withPastRetirements(List<RetirementSpan> list) {
        return new Person(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds,
                patronIds, grades, terms, contact, aliases, origin, List.copyOf(list), tags, snapshots, statementLines, termsHistory, flagShown, approver);
    }

    /** A person never transferred ({@code origin}: the sheet a transferred person came from; null: none). */
    public Person(long id, String sheetId, String name, String grade, long version, int statementCount,
            BigDecimal statedTotal, LocalDate statementDate, LocalDate retiredFrom, List<HoldSpan> holds, List<Long> patronIds,
            List<GradeFrom> grades, Integer terms, String contact, List<String> aliases) {
        this(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds, patronIds,
                grades, terms, contact, aliases, null);
    }

    /** The person with the sheet they came from. */
    public Person withOrigin(String from) {
        return new Person(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds,
                patronIds, grades, terms, contact, aliases, from, pastRetirements, tags, snapshots, statementLines, termsHistory, flagShown, approver);
    }

    /** A person without aliases. */
    public Person(long id, String sheetId, String name, String grade, long version, int statementCount,
            BigDecimal statedTotal, LocalDate statementDate, LocalDate retiredFrom, List<HoldSpan> holds, List<Long> patronIds,
            List<GradeFrom> grades, Integer terms, String contact) {
        this(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds, patronIds,
                grades, terms, contact, List.of());
    }

    /** The person with these aliases. */
    public Person withAliases(List<String> list) {
        return new Person(id, sheetId, name, grade, version, statementCount, statedTotal, statementDate, retiredFrom, holds,
                patronIds, grades, terms, contact, List.copyOf(list), origin, pastRetirements, tags, snapshots, statementLines, termsHistory, flagShown, approver);
    }

    /** Whether the person has any hold. */
    public boolean held() {
        return !holds.isEmpty();
    }

    /** Whether a hold covers the date. */
    public boolean heldOn(LocalDate date) {
        return holds.stream().anyMatch(h -> h.covers(date));
    }

    /** Whether the person's retirement date is reached on {@code today} (today on or after it). */
    public boolean retiredOn(LocalDate today) {
        return retiredFrom != null && today != null && !today.isBefore(retiredFrom);
    }

    /**
     * The dates whose open claims (unbound by a statement) leave every live total as of {@code today}: every date once
     * the person's retirement date is reached. A hold leaves no claim out of a total (it only takes away a pool cut).
     */
    public java.util.function.Predicate<LocalDate> leftOutLive(LocalDate today) {
        boolean retiredNow = retiredOn(today);
        return date -> retiredNow;
    }

    public boolean retired() {
        return retiredFrom != null;
    }

    /** The grade in force on a date: the one with the latest from-date on or before it. */
    public String gradeOn(LocalDate date) {
        GradeFrom best = null;
        for (GradeFrom g : grades) {
            if (g.from() != null && date != null && g.from().isAfter(date)) continue;
            if (best == null || (best.from() != null ? g.from() != null && g.from().isAfter(best.from()) : g.from() != null)) {
                best = g;
            }
        }
        return best == null ? grade : best.grade();
    }
}
