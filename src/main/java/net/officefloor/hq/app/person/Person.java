package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.List;

/**
 * A person on a sheet: a name and a grade (A, B or C) — the one in force on the sheet's today, out of their dated
 * {@code grades} — at a version bumped on every edit, with how many
 * statements they have had, the last one's due-total in cents (null when n/a or none) and its date (null when none),
 * the date they are retired from (null when not retired; set means retired at once, whatever the date), and
 * their holds (each from a from-date to an optional to-date: a person held on a day gets no pool cut that day;
 * their claims count in every total all the same), and the ids of
 * the people they have named as their patrons, and their contact (null when none), and their aliases sorted as names
 * are compared, and the sheet they were transferred from (null when never transferred), and their past retirements
 * (each from its from-date to the day they were unretired), in the order they ended, and their tags (lower-cased,
 * sorted, comma separated without spaces; null for none), and their snapshot lines ("<day left> <due-total>"), oldest first, and their statement lines still standing
 * ("<statement date> <due-total>", "n/a" when none), oldest first (null in history taken before they were kept);
 * {@code terms} are their own terms in force on the sheet's today (null: none), out of {@code baseTerms} (from the
 * beginning of time) and their {@code datedTerms}, oldest first.
 */
public record Person(long id, String sheetId, String name, String grade, long version,
        int statementCount, Long statedTotalCents, LocalDate statementDate, LocalDate retiredFrom, List<Hold> holds, List<Long> patronIds,
        List<GradeFrom> grades, Integer terms, String contact, List<String> aliases,
        String originSheetId, List<Hold> pastRetirements, String tags, List<String> snapshots,
        List<String> statementLines, Integer baseTerms, List<TermsFrom> datedTerms) implements java.io.Serializable {

    /** A person who has had no statement and is not retired. */
    public Person(long id, String sheetId, String name, String grade, long version) {
        this(id, sheetId, name, grade, version, 0, null, null, null, List.of(), List.of(), List.of(new GradeFrom(grade, null)), null, null, List.of(), null, List.of(), null, List.of(), List.of(), null, List.of());
    }

    /**
     * This person as seen at the end of a date: leaving out the snapshot lines of days left on or after it (a day's
     * snapshot is taken as the sheet's today moves off it, so it had not been taken by the end of that day).
     */
    public Person withSnapshotsBefore(LocalDate date) {
        if (snapshots == null || snapshots.isEmpty()) return this;
        String day = date.toString();
        List<String> kept = snapshots.stream().filter(s -> s.substring(0, Math.min(10, s.length())).compareTo(day) < 0).toList();
        if (kept.size() == snapshots.size()) return this;
        return new Person(id, sheetId, name, grade, version, statementCount, statedTotalCents, statementDate, retiredFrom,
                holds, patronIds, grades, terms, contact, aliases, originSheetId, pastRetirements, tags, kept, statementLines,
                baseTerms, datedTerms);
    }

    /** This person as seen at a date: their own terms those in force on it. */
    public Person withTermsOn(LocalDate date) {
        Integer own = ownTermsOn(date);
        if (java.util.Objects.equals(own, terms)) return this;
        return new Person(id, sheetId, name, grade, version, statementCount, statedTotalCents, statementDate, retiredFrom,
                holds, patronIds, grades, own, contact, aliases, originSheetId, pastRetirements, tags, snapshots, statementLines,
                baseTerms, datedTerms);
    }

    /** The grade in force on a date: the one with the latest from-date on or before it. */
    public String gradeOn(LocalDate date) {
        String g = GradeFrom.inForce(grades, date);
        return g == null ? grade : g;
    }

    /**
     * Whether a claim has a live figure at a grade other than the one in force on the sheet's today, or one
     * dated on or before today (a rate that has since ended): such a claim keeps its figure in the person's
     * due-total even when today's grade has no rate.
     */
    public boolean figuredAtEarlierGrade(net.officefloor.hq.app.claim.Claim c, Long live, LocalDate today) {
        return live != null && (!gradeOn(c.date()).equals(gradeOn(today)) || !c.date().isAfter(today));
    }

    /**
     * The terms in days for a claim of theirs created now: those in force on the sheet's today (the day the claim
     * is created), whatever the claim's date — their own terms, else those of the grade they have that day, else
     * the sheet's that day.
     */
    public int termsForNewClaim(net.officefloor.hq.app.setting.SettingsRepository settings) {
        LocalDate today = settings.sheetToday(sheetId);
        return termsOn(settings, today != null ? today : LocalDate.now());
    }

    /**
     * The terms in days in force on {@code date}: their own terms, else those of their grade
     * in force then, else the sheet's then.
     */
    public int termsOn(net.officefloor.hq.app.setting.SettingsRepository settings, LocalDate date) {
        Integer own = ownTermsOn(date);
        return own != null ? own : settings.termsFor(sheetId, gradeOn(date), date);
    }

    /**
     * Their own terms in force on a date (null: none): the dated ones with the latest from-date on or before it,
     * else those from the beginning of time.
     */
    public Integer ownTermsOn(LocalDate date) {
        if (datedTerms == null && baseTerms == null) return terms;   // kept before dated terms were
        TermsFrom dated = TermsFrom.inForce(datedTerms, date);
        return dated != null ? dated.days() : baseTerms;
    }

    /** The grace days for a claim of theirs dated {@code date}: those of their grade in force then, in force then (0 for none). */
    public int graceOn(net.officefloor.hq.app.setting.SettingsRepository settings, LocalDate date) {
        return settings.graceFor(sheetId, gradeOn(date), date);
    }

    /** Whether the person is retired: a retirement date is set, whatever it is. */
    public boolean retired() {
        return retiredFrom != null;
    }

    /** Whether a claim on this date is refused because it falls after the person's retirement date. */
    public boolean retiredBefore(LocalDate date) {
        return retiredFrom != null && date.isAfter(retiredFrom);
    }

    /** The past retirement a claim on this date falls within (after its from, before its to), or null when none. */
    public Hold pastRetirementOver(LocalDate date) {
        return pastRetirements.stream().filter(r -> date.isAfter(r.from()) && date.isBefore(r.to()))
                .findFirst().orElse(null);
    }

    /** Whether the person has any hold, whatever its dates. */
    public boolean held() {
        return !holds.isEmpty();
    }

    /** Whether a date falls within one of the person's holds. */
    public boolean heldOn(LocalDate date) {
        return holds.stream().anyMatch(h -> h.covers(date));
    }

    /** Whether the person's retirement date is reached on {@code today} (today on or after it). */
    public boolean retiredOn(LocalDate today) {
        return retiredFrom != null && !today.isBefore(retiredFrom);
    }

    /**
     * Whether a claim of theirs is left out of the live totals as retired: it is OPEN or PENDING, not bound by a
     * statement, and their retirement date is reached on {@code today}. A hold (theirs or the claim's) leaves
     * nothing out: it only takes them out of the pools' cuts.
     */
    public boolean leftOut(net.officefloor.hq.app.claim.Claim c, LocalDate today) {
        return c.status().isOpen() && !c.stated() && retiredOn(today);
    }

    /**
     * Whether this claim of theirs counts in their claimed (and the claimed-total): a hold does not take it out —
     * it counts unless it is deferred past the sheet's {@code today}, or unstated, open and their retirement date is
     * reached on {@code today}.
     */
    public boolean countsClaimed(net.officefloor.hq.app.claim.Claim c, LocalDate today) {
        return c.counts() && !c.deferredOn(today) && !(c.status().isOpen() && !c.stated() && retiredOn(today));
    }

    /**
     * Whether this claim of theirs counts in the live totals: it counts, unless it is left out as retired
     * (see {@link #leftOut}), or it is deferred past the sheet's {@code today}.
     */
    public boolean countsLive(net.officefloor.hq.app.claim.Claim c, LocalDate today) {
        return c.counts() && !c.deferredOn(today) && !leftOut(c, today);
    }
}
