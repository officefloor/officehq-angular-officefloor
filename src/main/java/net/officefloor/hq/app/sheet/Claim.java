package net.officefloor.hq.app.sheet;

/**
 * A claim of a person, as sent to the screen: amount with two decimals, date as yyyy-MM-dd, note (may be
 * empty), and due: amount times the rate of the person's grade divided by 100, rounded half to even to two
 * decimals, or "n/a" when the grade has no rate (shown whatever the status) — for a SETTLED claim, the due
 * fixed when it was settled (live if no rate applied then); the rate is the one in force on the claim's date, and status (DRAFT, OPEN,
 * SETTLED or VOID), number: given when opened, null for a draft (a voided claim keeps the one it had), and openedBy: the user who
 * opened it, null when it was never opened (or opened before this was recorded); stated: bound by the person's last
 * statement to the due it had then (shown and totalled instead of the live due; a settled claim's fixed due wins);
 * period: the name of the sheet's period whose dates contain the claim's due-by, null when none does; dueBy: its date
 * plus the terms of its person's grade in force on its date (the sheet's terms when the grade has none), fixed when
 * the claim was created (yyyy-MM-dd); overdue: OPEN with its due-by before the sheet's today. figure: the rate figure
 * (amount times rate, no floor), or the due a statement bound. A live claim's due is its figure raised to the floor in force
 * on its date, plus its late charge (overdue only, worked out on that floored figure, compounding each 30 days);
 * a statement binds the due as shown, late charge included: while bound, the claim shows and totals that figure and its
 * late charge no longer follows the sheet's today; a settled claim keeps its frozen due. corrects: for a correction (a negative amount), the
 * number of the SETTLED claim of the same person it corrects, else null; a correction's due has no floor and no late charge.
 * log: its status log, oldest first, one line per status it has had: {@code <STATUS> by <user> on <date> due=<due>},
 * the date the sheet's today and the due the claim's due at the moment of the change.
 * deferred: deferred (when OPEN, kept if then voided) until a date after the sheet's today and not bound by a statement (it counts in no total, is not overdue, cannot be
 * settled and is left unbound by a statement); deferredUntil: the date it was last deferred until (kept once that date has passed), else null.
 * proofs: how many proofs were added to it (0 unless raised); proofsByKind: that count per kind (receipt, photo).
 * splitFrom: for a claim split off another, the number of the claim it was split from; else null.
 * lockedBy: the user whose open editor locks it for other users, else null.
 * lateEntry: added while the period its date lies in was soft-closed.
 * reminded: the last sheet-today a reminder was written for it (yyyy-MM-dd), else null.
 * ref: its external reference (unique on the sheet, ignoring case), else null.
 * tags: its tags, sorted (empty for none).
 * comments: its comments, oldest first: {@code <user> on <date>: <text>}, the date the sheet's today when written.
 * batch: the number of the bulk settle batch that settled it, else null (settled one at a time or never).
 * lines: its lines, in the order added: {@code <label> <qty> x <unit>}; with lines, its amount is their quantities
 * times unit amounts added up.
 * reviewLate: REVIEW, and the sheet's today after the day it went to REVIEW (the sheet's today then) plus the review SLA (none: never).
 * waived: a steward waived its late charge; it bears none from then on, whatever its overdue state.
 * held: held by a toggle on the claim; it still counts in every total.
 * counting: whether its due counts in the live totals (not deferred, its status counts, not left out by a hold or retirement).
 * shares: the other people holding a share of it, in the order shared, each as {@code <name> <share>}; a holder's
 * part is the amount times their share / 100 times their own grade's rate on its date / 100, rounded like it
 * (0.00 with no rate; a settled claim's parts are its frozen due times their share / 100, half to even), counted in their totals and taken off its person's.
 * pendingLate: PENDING, and the sheet's today after the day it last went to PENDING (the sheet's today then) plus the pending SLA (none: never).
 * reviewAssigned: the user a steward last assigned it to for review (kept once it leaves REVIEW), else null.
 */
public record Claim(long id, String amount, String date, String note, String due, String status, String number, String openedBy,
        boolean stated, String period, String dueBy, boolean overdue, String figure,
        String corrects, java.util.List<String> log, boolean deferred, String deferredUntil, int proofs,
        String splitFrom, String lockedBy, boolean lateEntry, String reminded, String ref,
        java.util.List<String> tags, boolean counting, java.util.List<String> comments, String batch,
        java.util.List<String> lines, boolean reviewLate, boolean waived,
        java.util.Map<String, Integer> proofsByKind, boolean held,
        java.util.List<String> shares, String reviewAssigned, boolean pendingLate, int policy) {
}
