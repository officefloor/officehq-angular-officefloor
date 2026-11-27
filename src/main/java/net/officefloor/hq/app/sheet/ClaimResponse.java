package net.officefloor.hq.app.sheet;

import java.util.List;

/**
 * A claim on a person: its amount with two decimals, its date (yyyy-mm-dd), its note, and its due (the
 * amount at its person's grade's rate, or for a settled claim the due fixed when it was settled; null when
 * there is none; an overdue claim's due adds, per full 30 days overdue, the late percent in force on that boundary date of its figure plus the earlier boundaries' charges)
 * and its status (DRAFT, OPEN, PENDING,
 * SETTLED or VOID), and its number (null when it has none: a draft, or a claim voided while a draft), and
 * who opened it (null when it was never opened), and whether its person's last statement bound its figure,
 * and the name of the period whose dates contain its due-by (null when none does), and its due-by (its date
 * plus the sheet's terms) and whether it is overdue (OPEN or PENDING with its due-by before the sheet's today), and
 * for a correction the number of the claim it corrects (null otherwise), and its status log, oldest first, and
 * whether it counts toward the live totals (OPEN, PENDING or SETTLED, and not an open claim of a person whose
 * retirement today has reached that no statement bound, and not deferred; a hold does not take it out), and whether it is deferred (OPEN with a
 * deferred-until date the sheet's today has not reached, and no statement binding it) and its deferred-until date (null when never deferred), and its proofs count, and for a claim split off another
 * the number of the claim it was split from (null otherwise), and the user whose open editor locks it (null when
 * it is not locked), and whether it was added while its period was soft-closed (a late entry), and the last
 * sheet-today a reminder was written for it (null when never reminded), and its external reference (null when none), and its tags, sorted, and its comments, in the order written, and the number of the settle batch that settled it (null when it was not settled by a bulk settle), and its lines, in the order added, and whether it is late for review (REVIEW, with the day it went to
 * REVIEW plus the sheet's review SLA before the sheet's today), and whether its late charge is waived (it then bears none),
 * and its proofs count per kind (receipt, photo), and whether it is held (a held claim still counts in every
 * total; the flag stays when its status moves on), and its shares as "<name> <share>", comma and space separated, in
 * the order shared (blank when none), and the user its review is assigned to (null when never assigned; kept when
 * its status moves on), and whether it is late pending (PENDING, with the sheet's today it last went to PENDING plus
 * the sheet's pending SLA before the sheet's today), and the policy version in force on its date (how many policy
 * versions have no from-date or one on or before it).
 */
public record ClaimResponse(long id, String amount, String date, String note, String due,
        String status, String number, String openedBy, boolean stated, String period,
        String dueBy, boolean overdue, String corrects, List<ClaimLogLine> log,
        boolean counted, boolean deferred, String deferredUntil, int proofs,
        String splitFrom, String lockedBy, boolean lateEntry, String reminded, String ref,
        List<String> tags, List<ClaimComment> comments, Integer batch, List<ClaimLine> lines,
        boolean reviewLate, boolean waived, java.util.Map<String, Integer> proofKinds, boolean held,
        String shares, String reviewAssignee, boolean pendingLate, int policy) {
}
