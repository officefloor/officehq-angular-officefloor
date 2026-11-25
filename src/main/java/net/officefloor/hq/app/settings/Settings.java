package net.officefloor.hq.app.settings;

import java.util.List;

/** A sheet's settings as the screen shows them: the clerk limit (two decimals; null when there is
 *  no limit), the roles set for user names (a name not listed is a clerk), and the floor (two
 *  decimals): the least a claim's live due can be, and the terms in days: a claim's due-by is its
 *  date plus the terms, and the late percent (two decimals): an overdue claim's due gains this
 *  share of its figure for every full 30 days it is overdue, and the policy date (yyyy-mm-dd; blank
 *  when unset, the sheet's today then serving): a claim dated before it rounds half up, one on or
 *  after it half to even, and the period numbering from-date (yyyy-mm-dd; blank when off): while the
 *  sheet's today is on or after it, an opened claim is numbered within its period, and the terms in
 *  days set for each grade (a grade not listed uses the sheet's terms), and the cap (two decimals;
 *  null when there is none): the most a person's due-total can be. Each figure is the one in force on
 *  the sheet's today; {@code dated} lists every value recorded per key (floor, late-pct, terms,
 *  terms-<grade>, clerk-limit, cap) with its from-date, in from-date order; {@code permissions} is the
 *  permission matrix: per action (open, settle, void, reassign, close, reopen, today) the comma separated
 *  roles that may take it, an action not listed keeping the standing rule; {@code graceDays} is the
 *  whole number of grace days (blank when off) after a period's to-date before a today change closes it;
 *  {@code delegations} lists the steward role's delegations in the order made; {@code entryDate}
 *  (yyyy-mm-dd; blank when off) is the default date of a new claim, in place of the sheet's today; {@code pot} (two decimals;
 *  blank when none, not dated) is the sum the balanced pools that are members of none split among their members by share (a member pool splits its cut); {@code parent}
 *  (blank when none, not dated) is the id of the parent sheet whose rates serve a grade with none in force here;
 *  {@code fiscalStartMonth} (1 to 12, 1 unless set, not dated) is the month a fiscal year starts;
 *  {@code alertThreshold} (two decimals; blank when off, not dated) is the due-total above which a person crossing it is alerted;
 *  {@code escalateAfter} (whole days; blank when off, not dated) is the gap since a claim's previous reminder at which reminding it escalates it;
 *  {@code reviewSla} (whole days; blank when none, not dated): a REVIEW claim whose review day plus it is before the sheet's today is review-late;
 *  {@code proofKinds} (comma separated kinds, receipt or photo; blank when none, not dated): while set, a claim above the proof threshold needs a proof of each;
 *  {@code defaultGrade} (A, B or C; blank when unset, A then serving, not dated): the grade quick-add gives a new person and an imported line with a blank grade takes;
 *  {@code scoreMid} and {@code scoreHigh} (whole numbers; blank when unset, not dated): while both are set each person
 *  shows a band, HIGH at or above the high one, MID at or above the mid one, else LOW;
 *  {@code scoreLog} (on, or blank for off; not dated): while on, a today change writes a SCORE line per person before the SNAPSHOT lines;
 *  {@code pendingSla} (whole days; blank when none, not dated): a PENDING claim whose pending day plus it is before the sheet's today is pending-late;
 *  {@code maxOpen} (a whole number; blank when none, not dated): opening a claim for a person already holding that many OPEN or PENDING claims is refused;
 *  {@code policyVersions} lists the policy versions in the order made (version n at index n-1), each by the from-date
 *  (yyyy-mm-dd) it is in force from, null for none (counts on every date): the current version is their number. */
public record Settings(String clerkLimit, List<Role> roles, String floor, int terms, String latePct,
        String policyDate, String periodNumberingFrom, java.util.Map<String, Integer> gradeTerms,
        String cap, java.util.Map<String, List<Dated>> dated, java.util.Map<String, String> permissions,
        String graceDays, List<Delegation> delegations, String entryDate, String pot, String parent,
        int fiscalStartMonth, String alertThreshold, String escalateAfter, String reviewSla, String proofKinds,
        String defaultGrade, String scoreMid, String scoreHigh, String scoreLog, String maxOpen,
        String pendingSla, List<String> policyVersions) implements java.io.Serializable {

    /** A delegation of the steward role to a user for an inclusive range (yyyy-mm-dd), by a steward. */
    public record Delegation(String user, String from, String to, String by) implements java.io.Serializable {
    }

    /** A value recorded from a date (yyyy-mm-dd): two decimals, or days for terms; null for none. */
    public record Dated(String from, String value) implements java.io.Serializable {
    }
}
