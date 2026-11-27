package net.officefloor.hq.app.sheet;

import java.util.List;

/**
 * A person on a sheet, with their claims (newest first), claimed (the sum of their OPEN, PENDING and SETTLED claims' amounts, leaving out claims that correct another) and dueTotal
 * (the sum of their OPEN, PENDING and SETTLED claims' rounded dues; null when their grade has no rate today and no
 * settled claim keeps a due), and their statements: how many were taken, the last one's due-total (null
 * when none was taken or it was n/a) and its date (null when none was taken), and whether they are retired
 * (a retirement date is set, whatever it is) and from when (null when not retired), and whether they are
 * on hold (whether they have any hold; their claims still count in every total, a hold in force on the
 * sheet's today only takes their cut of a pool), and how many of their counted claims are
 * overdue and the sum of those claims' dues (two decimals), and their patrons as "<name> (<grade today>) <share>" (sorted by name; 100.00 split
 * equally in the order named, each share rounded half to even, the remainder to the first-named) and backing (each
 * patron's frozen figures on their SETTLED claims dated within the 90 days up to and including the sheet's
 * today, added up, times their share / 100, summed and rounded half to even; 0.00 with none), and their holds in the order they were added,
 * and their excess (how far the sum of their figures is above the sheet's cap less their cut total (not below
 * 0.00), two decimals; 0.00 when not above it, with no cap, or when their due-total is n/a). dueTotal is at most the cap less their cut
 * total (not below 0.00). periods holds,
 * for each period of the sheet in date order, the person's due-total for it. watchers are the users watching
 * the person, in the order they started watching. terms are the person's own terms in days (null = none). contact is the person's contact (null = none).
 * tags are the person's tags, sorted.
 * aliases are the person's aliases, sorted as names are (ignoring case). clashing is whether their name or one of
 * their aliases is used as a name or alias on another sheet of the sheet's tree (its ancestors and descendants).
 * active is whether they have an OPEN or PENDING claim that counts dated within the 30 days up to and including
 * the sheet's today. aged0to30, aged31to60 and aged61 split the dues of their OPEN and PENDING claims that count
 * by the claim's age on the sheet's today (days from its date): 0 to 30 (a claim dated after today included),
 * 31 to 60, and 61 or more; two decimals. settledTotal is the dues of their SETTLED claims that count (at their
 * frozen figures, corrections included) and openTotal the dues of their OPEN and PENDING claims that count; two
 * decimals, the two adding up to the due-total before the cap. cutTotal is their cuts across every pool they are a
 * member of, added up (a pool that shows no cut for them adds nothing); two decimals. origin is the sheet they
 * were transferred from (null when they were not transferred in). retirements are the person's past retirements
 * (each "<from> to <the day unretired>"), in the order they ended. snapshots are the person's snapshot lines (each
 * "<the day being left> <due-total>", n/a for none), one per SNAPSHOT written for them, oldest first.
 * statementLines are the person's statements still standing (each "<statement date> <due-total>", n/a for none),
 * in the order taken (a statement as of an earlier date stays where it was taken), those a merge or transfer
 * brought over among them. flag is the reason the person is flagged while the flag is in force (the sheet's today on
 * or before its until date); null otherwise. approver is the user who may approve or reject the person's PENDING
 * claims as a steward may; null when none. score is their settled figures (settledTotal, corrections left out) divided by 100, minus 5 for
 * every overdue claim of theirs that counts (overdueCount), rounded half to even to a whole number.
 * timeline is one line per dated thing about the person, in date order and on one date grade changes, then claims,
 * then holds, then retirements, then unretirements (lines of one kind sorted as text): "<date> grade <grade>",
 * "<date> claim <amount> <status>", "<date> hold[ to <date>]", "<date> retired", "<date> unretired".
 * openCount and settledCount are how many of their claims are OPEN and SETTLED (by status alone).
 */
public record PersonResponse(long id, String name, String grade, String claimed, String dueTotal,
        List<ClaimResponse> claims, long version,
        int statementCount, String statedTotal, String statementDate, boolean retired, String retiredFrom, boolean held,
        int overdueCount, String overdueTotal, List<String> patrons, String backing,
        List<HoldResponse> holds, String excess, List<PersonPeriodResponse> periods,
        List<String> watchers, Integer terms, boolean active, String aged0to30, String aged31to60,
        String aged61, String settledTotal, String openTotal, String contact, List<String> aliases,
        boolean clashing, String cutTotal, String origin, List<String> retirements, List<String> tags,
        List<String> snapshots, List<String> statementLines, String flag, String approver, long score,
        List<String> timeline, int openCount, int settledCount) {

    /** A person's score: settled figures / 100, minus 5 per overdue counted claim, rounded half to even. */
    static long score(java.math.BigDecimal settledTotal, int overdueCount) {
        return settledTotal.movePointLeft(2).subtract(java.math.BigDecimal.valueOf(5L * overdueCount))
                .setScale(0, java.math.RoundingMode.HALF_EVEN).longValueExact();
    }

    /** How many of the claims have the status. */
    static int countStatus(List<ClaimResponse> claims, String status) {
        return (int) claims.stream().filter(c -> status.equals(c.status())).count();
    }

    /** This person with their per-period due-totals. */
    PersonResponse withPeriods(List<PersonPeriodResponse> list) {
        return new PersonResponse(id, name, grade, claimed, dueTotal, claims, version, statementCount, statedTotal,
                statementDate, retired, retiredFrom, held, overdueCount, overdueTotal, patrons, backing, holds, excess,
                list, watchers, terms, active, aged0to30, aged31to60, aged61, settledTotal, openTotal, contact, aliases, clashing, cutTotal, origin, retirements, tags, snapshots, statementLines, flag, approver, score, timeline, openCount, settledCount);
    }

    /** This person with their cut total. */
    PersonResponse withCutTotal(String total) {
        return withCutTotal(total, dueTotal, excess);
    }

    /** This person with their cut total, and their due-total and excess as the cap leaves them given it. */
    PersonResponse withCutTotal(String total, String dueTotal, String excess) {
        return new PersonResponse(id, name, grade, claimed, dueTotal, claims, version, statementCount, statedTotal,
                statementDate, retired, retiredFrom, held, overdueCount, overdueTotal, patrons, backing, holds, excess,
                periods, watchers, terms, active, aged0to30, aged31to60, aged61, settledTotal, openTotal, contact, aliases,
                clashing, total, origin, retirements, tags, snapshots, statementLines, flag, approver, score, timeline, openCount, settledCount);
    }
}
