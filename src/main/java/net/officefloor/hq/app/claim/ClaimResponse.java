package net.officefloor.hq.app.claim;

/** A claim as the screen shows it: amount with two decimals, date as yyyy-mm-dd, status DRAFT, OPEN, REVIEW (opened above the review threshold, awaiting a steward; no number yet), SETTLED or VOID,
 * number given when settled or approved (none while OPEN, PENDING or REVIEW; a claim numbered when it was opened keeps that number): "FY<yyyy>-<n>", the next number of the sheet's tree for the fiscal year its due-by falls in (shared by every sheet of the tree; a claim opened before keeps its plain number), or with period numbering on "<period>-<n>" / "X-<n>" (null for a draft; a voided claim keeps its number), settledDue the due fixed when it was settled
 * (null when it is not settled, or was settled while its grade had no rate), openedBy the user who opened it
 * (null for a claim never opened), stated whether the claim is bound to a figure by its person's last statement,
 * statedDue that bound figure (null when unbound, or when the figure was n/a), and corrects the number of the
 * settled claim a correction (a negative amount) corrects (null for any other claim), and listed the key its person's
 * claims are listed by, newest (highest) first, and dueBy the due-by fixed when it was created (yyyy-mm-dd), and log its
 * status log, oldest first: "<STATUS> by <user> on <date> due=<due>", and deferUntil the date an OPEN claim was
 * deferred until (null when never deferred), and deferred whether it is deferred now: OPEN with that date after the
 * sheet's today and the claim unbound (a deferred claim counts in no total, is not overdue, cannot be settled and is left unbound by a
 * statement), and proofs the number of proofs added to it, and splitFrom the number of the claim it was split from (null for
 * a claim that was not split off another), and lockedBy the user whose open editor locks it for everyone else
 * (null when no editor holds it), and lateEntry whether it was added while its period was soft-closed, and reminded the last day (yyyy-mm-dd) a reminder was
 * written for it (null when never reminded), and ref its external reference, unique on the sheet without regard to case (null
 * when none was given), and tags its tags, sorted and comma separated ("a,b"; null when none), and comments its comments,
 * oldest first: "<user> on <date>: <text>", and batch the number of the bulk settle batch that settled it
 * (null when settled one at a time or never settled), and lines its lines, in the order added:
 * "<label> <qty> x <unit>" (a claim with lines has their quantities times unit amounts added up for its amount), and added
 * the order claims were added in, across every sheet (a forward-only rate applies only to claims added after it was saved), and waived whether a steward waived its late charge
 * (a waived claim bears no late charge, whatever its overdue state), and photoProofs how many of its proofs are photos
 * (the rest are receipts), and held whether the claim is held by its own toggle (while OPEN or PENDING and unbound by
 * a statement; it still counts in every total, as a held person's claims do), and shares the people it is shared with, in
 * the order they were added, each with the share percent of its due they hold, and reviewAssigned the user a steward
 * assigned it to while it was in REVIEW (null when never assigned). */
public record ClaimResponse(long id, long personId, String amount, String date, String note, String status,
        String number, String settledDue, String openedBy, boolean stated, String statedDue,
        String corrects, long listed, String dueBy, java.util.List<String> log, String deferUntil,
        boolean deferred, int proofs, String splitFrom, String lockedBy, boolean lateEntry, String reminded, String ref, String tags, String voidReason,
        java.util.List<String> comments, Integer batch, java.util.List<String> lines, long added, boolean waived, int photoProofs, boolean held,
        java.util.List<ClaimShare> shares, String reviewAssigned) {

    /** This claim with its status log. */
    public ClaimResponse withLog(java.util.List<String> log) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, listed, dueBy, log, deferUntil, deferred, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, voidReason, comments, batch, lines, added, waived, photoProofs, held, shares, reviewAssigned);
    }

    /** This claim with its comments, oldest first: "<user> on <date>: <text>". */
    public ClaimResponse withComments(java.util.List<String> comments) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, listed, dueBy, log, deferUntil, deferred, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, voidReason, comments, batch, lines, added, waived, photoProofs, held, shares, reviewAssigned);
    }

    /** This claim with its lines, in the order added: "<label> <qty> x <unit>". */
    public ClaimResponse withLines(java.util.List<String> lines) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, listed, dueBy, log, deferUntil, deferred, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, voidReason, comments, batch, lines, added, waived, photoProofs, held, shares, reviewAssigned);
    }

    /** This claim with its shares, in the order they were added. */
    public ClaimResponse withShares(java.util.List<ClaimShare> shares) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, listed, dueBy, log, deferUntil, deferred, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, voidReason, comments, batch, lines, added, waived, photoProofs, held, shares, reviewAssigned);
    }

    /** This claim taken at another status (to judge whether it counted then). */
    public ClaimResponse withStatus(String status) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, listed, dueBy, log, deferUntil, deferred, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, voidReason, comments, batch, lines, added, waived, photoProofs, held, shares, reviewAssigned);
    }
}
