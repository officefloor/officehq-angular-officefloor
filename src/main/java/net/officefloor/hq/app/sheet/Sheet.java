package net.officefloor.hq.app.sheet;

import java.util.List;

/**
 * A loaded sheet, as sent to the screen. {@code today} is the sheet's own date (yyyy-MM-dd);
 * {@code people} are listed in the order they were added; {@code claimedTotal} is everyone's
 * claimed added up, with two decimals; {@code rates} are the grades' rates in force on the sheet's
 * today (grade order; a grade with none is left out); {@code dueTotal} is everyone's due-total added up,
 * skipping n/a, with two decimals, leaving out the single highest and single lowest when three or more have a figure; {@code rateHistory} is every rate set on the sheet, by grade then from-date
 * (a rate with no from-date first); {@code periods} are the sheet's periods in from-date order, each with its due-total;
 * {@code roles} are the roles assigned on the sheet, by user name (a name not listed is a clerk); the dated settings
 * (clerk limit, floor, terms, grades' terms, late percent, cap) are those in force on the sheet's today; {@code clerkLimit}
 * is the most a clerk may settle a claim's due at, two decimals, null for no limit; {@code floor} is the least a claim's live due
 * is, two decimals; {@code terms} is the number of days after its date a claim is due by (14 unless changed);
 * {@code gradeTerms} are the terms set for grades, by grade (a grade without its own uses {@code terms});
 * {@code overdueCount} and {@code overdueTotal} are everyone's overdue count and overdue-total added up (the
 * overdue-total leaving out the single highest and single lowest figure when there are three or more people);
 * {@code latePct} is the late percent, two decimals (0.00 unless changed); {@code policyDate} is the policy date
 * (yyyy-MM-dd), null when blank (the sheet's today); {@code periodNumberingFrom} is the date (yyyy-MM-dd) from which
 * claims opened are numbered within their period, null when off; {@code cap} is the most a person's due-total plus cut total is,
 * two decimals, null for no cap; {@code proofThreshold} is the due above which a claim needs a proof to be
 * settled or approved, two decimals, null for none; {@code permissions} are the roles (comma separated) set for
 * each action of the permission matrix, by action (an action on its standing rule is left out); {@code graceDays}
 * is the grace days (not dated), null when off; {@code watchers} are the users watching each person, by person id,
 * in the order they started watching (a person no one watches is left out); {@code delegations} are the delegations of
 * the steward role made on the sheet, in the order they were made; {@code archived} is whether a steward
 * has archived the sheet (then every change to it is refused); {@code noteThreshold} is the due above which a
 * claim cannot be opened with an empty note, two decimals, null for none; {@code entryDate} is the entry date
 * (yyyy-MM-dd), the default date of a new claim while set, null when off (the sheet's today is);
 * {@code settledTotal} and {@code openTotal} are everyone's settled-total and open-total added up, the single highest
 * and single lowest figure left out when three or more people have one;
 * {@code holidays} are the sheet's holidays (yyyy-MM-dd) in date order; {@code gradeGrace} are the grace days in force
 * for grades on the sheet's today, by grade (a grade without any is left out); {@code tagTotals} is, for every tag ever
 * used on the sheet (sorted), the due of the counting claims that carry it added up (n/a skipped), two decimals;
 * {@code voidReasons} are the sheet's void reasons in the order they were added (while any, a void needs one of them);
 * {@code voidReasonCounts} is, per void reason on the list, the count of VOID claims voided with it;
 * {@code gradeProofThreshold} are the grades' own proof thresholds in force on the sheet's today, by grade (two
 * decimals; a grade without one is left out); {@code monthTotals} is, for every calendar month (yyyy-MM) any claim on
 * the sheet is dated in (sorted), the due of the counting claims dated in it added up (n/a skipped), two decimals;
 * {@code lastBatch} is the number of the sheet's last bulk settle batch, null when there has been none;
 * {@code templates} are the sheet's claim templates, by name; {@code pools} are the sheet's pools in the order they
 * were added; {@code pot} is the sheet's pot (not dated), two decimals, null for none; {@code parent} is the id of the parent
 * sheet (not dated), null when none;
 * {@code consolidatedPeopleCount} is the count of people over the sheet and all its descendants (the sheets naming it
 * as parent, and theirs, and so on), people whose names or aliases match (as names are compared) counted once;
 * {@code consolidatedDueTotal} and {@code consolidatedOverdueTotal} are the due-totals (n/a skipped) and overdue-totals
 * of all the people of that tree added up, the single highest and single lowest left out when three or more; the
 * as-of view shows every sheet of the tree as it stood at the end of the as-of date, that date as its today; {@code fiscalStartMonth} is the month (1 to 12, not dated) a fiscal year
 * starts in, 1 unless set; {@code alertThreshold} is the sheet's alert threshold (not dated), two decimals, null when
 * off; {@code rounding} is the rounding mode in force on the sheet's today (half-up or half-even), blank for none;
 * {@code classicDueTotal} is everyone's due-total added up, skipping n/a, not trimmed, two decimals;
 * {@code reviewThreshold} is the review threshold in force on the sheet's today (a claim opened with a due above the
 * one in force on its date goes to REVIEW), two decimals, null for none; {@code escalateAfter} is the escalation gap
 * in days (not dated), null when off; {@code crews} are the sheet's crews in the order they were added, each with its
 * lead, members and due-total (see {@link Crew}); {@code rateCalendar} is, for each month (yyyy-MM) of the sheet's
 * today's calendar year, each grade's rate in force on the first day of that month, by grade (a grade with none left out);
 * {@code reviewSla} is the review SLA in days (not dated), null for none; {@code reviewLateCount} is how many claims are
 * review-late (see {@link Claim}); {@code proofKinds} is the comma separated proof kinds (not dated), null for none;
 * {@code grades} are the sheet's grades: A, B and C, then those added to it in the order they were added;
 * {@code retiredGrades} are the grades retired on the sheet (kept by people on them, chosen for no one else);
 * {@code defaultGrade} is the default grade (not dated), null when unset (A applies);
 * {@code gradeClerkLimit} are the grades' own clerk limits in force on the sheet's today, by grade (two decimals; a
 * grade without one is left out: the sheet's clerk limit applies);
 * {@code notes} are the sheet's notes, newest first, each with the sheet's today when it was added and its user;
 * {@code aged0to30}, {@code aged31to60} and {@code aged61} are the sheet's age buckets: the people's (see {@link Person})
 * added up, not trimmed, two decimals;
 * {@code consolidatedGradeDueTotals} is, per grade of the sheet, the due-totals of the people on that grade (retired people
 * left out, n/a counted as nothing) added up over the sheet and all its descendants, two decimals;
 * {@code consolidatedStatusCounts} is, per claim status (DELETED left out), the count of claims in that status over the
 * sheet and all its descendants;
 * {@code scoreMid} and {@code scoreHigh} are the score thresholds (not dated, whole numbers), null when blank; while
 * both are set each person shows a band (HIGH, MID or LOW);
 * {@code maxOpen} is the maximum of OPEN or PENDING claims per person (not dated), null for none;
 * {@code consolidatedOverdueCount} is the count of overdue claims that count over the sheet and all its descendants;
 * {@code pendingSla} is the pending SLA in days (not dated), null for none; {@code pendingLateCount} is how many claims
 * are pending-late (see {@link Claim});
 * {@code cutTotal} is everyone's cut total (see {@link PoolMember}) added up, the single highest and single lowest
 * left out when three or more people have one;
 * {@code consolidatedSettledTotal}, {@code consolidatedOpenTotal} and {@code consolidatedCutTotal} are the settled-totals,
 * open-totals and cut totals of all the people of the sheet's tree added up, trimmed once over the tree;
 * {@code scoreLog} is the score log switch (not dated): while on, changing the sheet's today writes a SCORE line per person.
 */
public record Sheet(String id, String today, List<Person> people, String claimedTotal, List<Rate> rates,
        String dueTotal, List<Rate> rateHistory, List<Period> periods,
        List<Role> roles, String clerkLimit, String floor,
        int terms, java.util.Map<String, Integer> gradeTerms, int overdueCount, String overdueTotal, String latePct, String policyDate,
        String periodNumberingFrom, String cap, String proofThreshold,
        java.util.Map<String, String> permissions, Integer graceDays,
        java.util.Map<Long, List<String>> watchers, List<Delegation> delegations, boolean archived,
        String noteThreshold, String entryDate, String settledTotal, String openTotal, List<String> holidays,
        java.util.Map<String, Integer> gradeGrace, java.util.Map<String, String> tagTotals,
        List<String> voidReasons, java.util.Map<String, Integer> voidReasonCounts,
        java.util.Map<String, String> gradeProofThreshold, java.util.Map<String, String> monthTotals,
        String lastBatch, List<ClaimTemplate> templates, List<Pool> pools, String pot, String parent,
        int consolidatedPeopleCount, String consolidatedDueTotal, String consolidatedOverdueTotal, List<Plan> plans,
        int fiscalStartMonth, String alertThreshold, String rounding, String classicDueTotal, String reviewThreshold,
        Integer escalateAfter, List<Crew> crews,
        java.util.Map<String, java.util.Map<String, String>> rateCalendar, Integer reviewSla, int reviewLateCount,
        String proofKinds, List<SheetNote> notes, String defaultGrade,
        java.util.Map<String, String> gradeClerkLimit, String aged0to30, String aged31to60, String aged61,
        java.util.Map<String, String> consolidatedGradeDueTotals, java.util.Map<String, Integer> consolidatedStatusCounts,
        Integer scoreMid, Integer scoreHigh, boolean scoreLog, Integer maxOpen, int consolidatedOverdueCount,
        List<String> retiredGrades, List<String> grades, Integer pendingSla, int pendingLateCount,
        String cutTotal, String consolidatedSettledTotal, String consolidatedOpenTotal, String consolidatedCutTotal,
        int policyVersion, List<PolicyVersion> policyVersions) {
}
