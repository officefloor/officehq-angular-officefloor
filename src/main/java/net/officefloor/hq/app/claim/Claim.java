package net.officefloor.hq.app.claim;

/**
 * A claim as the screen sees it: its amount with two decimals, its date (yyyy-mm-dd), note and status
 * (DRAFT, OPEN, PENDING, SETTLED, VOID or DELETED) and number (given when opened; null for a draft; a voided claim keeps the number it had), and
 * due: the figure fixed when it was settled (two decimals), null while its due is live (not settled, or
 * settled while its grade had no rate), and openedBy: the user who opened it (null if never opened);
 * stated: whether the person's last statement bound it, statedDue the due it was bound to as shown then,
 * late charge and floor included (two decimals; null when it had none); corrects: the number of the settled claim a correction (negative
 * amount) corrects, null for any other claim; listed: its place in its person's list (higher is listed first:
 * newest first, and a claim moved to a person is listed first under them); dueBy: the date (yyyy-mm-dd) it is due by,
 * fixed when it was created from the terms of its person's grade on its date; log: its status log, one line per
 * status it has had, oldest first, as {@code <STATUS> by <user> on <date> due=<due>}; deferredUntil: the date
 * (yyyy-mm-dd) an OPEN claim was last deferred to, null when never deferred (see {@link #deferredOn}); proofs: how
 * many proofs have been added to it (0 at first); splitFrom: the number of the claim it was split off, null for
 * any other claim; lateEntry: whether it was added while the period its date lies in was soft-closed;
 * remindedOn: the sheet's today (yyyy-mm-dd) a reminder was last written for it, null when never reminded;
 * ref: its external reference, null when it has none; tags: its tags, sorted and comma separated (no spaces), null when
 * it has none; comments: its comments in the order written, each as {@code <user> on <date>: <text>};
 * batch: the number of the bulk settle (batch) that settled it, null when it was settled one at a time or never;
 * lines: its lines in the order added, each as {@code <label> <qty> x <unit>} (a claim with lines has their
 * quantities times unit amounts added up as its amount); addedSeq: its place in the order claims were added
 * (a forward-only rate applies only to claims added after it was saved); waived: whether a steward waived its
 * late charge (a waived claim bears no late charge from then on); proofPhotos: how many of its proofs are of
 * kind photo (the rest are receipts); held: whether the claim itself is held (a held claim still counts in every
 * total); shares: the people it is shared with and their share percents, in the order they were added;
 * reviewAssignee: the user a steward assigned its review to, null when none.
 */
public record Claim(long id, long personId, String amount, String date, String note, String status,
        String number, String due, String openedBy,
        boolean stated, String statedDue, String corrects, long listed, String dueBy,
        String deferredUntil, int proofs, String splitFrom, java.util.List<String> log,
        boolean lateEntry, String remindedOn, String ref, String tags,
        java.util.List<String> comments, Integer batch, java.util.List<String> lines, long addedSeq, boolean waived,
        int proofPhotos, boolean held, java.util.List<ClaimShare> shares, String reviewAssignee) {

    public Claim(long id, long personId, String amount, String date, String note, String status,
            String number, String due, String openedBy,
            boolean stated, String statedDue, String corrects, long listed, String dueBy,
            String deferredUntil, int proofs, String splitFrom, java.util.List<String> log,
            boolean lateEntry, String remindedOn, String ref, String tags,
            java.util.List<String> comments, Integer batch, java.util.List<String> lines, long addedSeq, boolean waived,
            int proofPhotos, boolean held, java.util.List<ClaimShare> shares) {
        this(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue, corrects, listed,
                dueBy, deferredUntil, proofs, splitFrom, log, lateEntry, remindedOn, ref, tags, comments, batch,
                lines, addedSeq, waived, proofPhotos, held, shares, null);
    }

    public Claim(long id, long personId, String amount, String date, String note, String status,
            String number, String due, String openedBy,
            boolean stated, String statedDue, String corrects, long listed, String dueBy,
            String deferredUntil, int proofs, String splitFrom, java.util.List<String> log,
            boolean lateEntry, String remindedOn, String ref, String tags,
            java.util.List<String> comments, Integer batch, java.util.List<String> lines, long addedSeq, boolean waived,
            int proofPhotos, boolean held) {
        this(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue, corrects, listed,
                dueBy, deferredUntil, proofs, splitFrom, log, lateEntry, remindedOn, ref, tags, comments, batch,
                lines, addedSeq, waived, proofPhotos, held, java.util.List.of());
    }

    public Claim(long id, long personId, String amount, String date, String note, String status,
            String number, String due, String openedBy,
            boolean stated, String statedDue, String corrects, long listed, String dueBy,
            String deferredUntil, int proofs, String splitFrom, java.util.List<String> log,
            boolean lateEntry, String remindedOn, String ref, String tags,
            java.util.List<String> comments, Integer batch, java.util.List<String> lines, long addedSeq, boolean waived,
            int proofPhotos) {
        this(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue, corrects, listed,
                dueBy, deferredUntil, proofs, splitFrom, log, lateEntry, remindedOn, ref, tags, comments, batch,
                lines, addedSeq, waived, proofPhotos, false);
    }

    public Claim(long id, long personId, String amount, String date, String note, String status,
            String number, String due, String openedBy,
            boolean stated, String statedDue, String corrects, long listed, String dueBy,
            String deferredUntil, int proofs, String splitFrom, java.util.List<String> log,
            boolean lateEntry, String remindedOn, String ref, String tags,
            java.util.List<String> comments, Integer batch, java.util.List<String> lines, long addedSeq, boolean waived) {
        this(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue, corrects, listed,
                dueBy, deferredUntil, proofs, splitFrom, log, lateEntry, remindedOn, ref, tags, comments, batch,
                lines, addedSeq, waived, 0);
    }

    public Claim(long id, long personId, String amount, String date, String note, String status,
            String number, String due, String openedBy,
            boolean stated, String statedDue, String corrects, long listed, String dueBy,
            String deferredUntil, int proofs, String splitFrom, java.util.List<String> log,
            boolean lateEntry, String remindedOn, String ref, String tags,
            java.util.List<String> comments, Integer batch, java.util.List<String> lines, long addedSeq) {
        this(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue, corrects, listed,
                dueBy, deferredUntil, proofs, splitFrom, log, lateEntry, remindedOn, ref, tags, comments, batch,
                lines, addedSeq, false);
    }

    public Claim(long id, long personId, String amount, String date, String note, String status,
            String number, String due, String openedBy,
            boolean stated, String statedDue, String corrects, long listed, String dueBy,
            String deferredUntil, int proofs, String splitFrom, java.util.List<String> log,
            boolean lateEntry, String remindedOn, String ref, String tags,
            java.util.List<String> comments, Integer batch, long addedSeq) {
        this(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue, corrects, listed,
                dueBy, deferredUntil, proofs, splitFrom, log, lateEntry, remindedOn, ref, tags, comments, batch,
                java.util.List.of(), addedSeq);
    }

    /** This claim with the given status log. */
    public Claim withLog(java.util.List<String> logged) {
        return new Claim(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue, corrects,
                listed, dueBy, deferredUntil, proofs, splitFrom, logged, lateEntry, remindedOn, ref, tags, comments, batch, lines, addedSeq, waived, proofPhotos, held, shares, reviewAssignee);
    }

    /** This claim with the given waived flag. */
    public Claim withWaived(boolean isWaived) {
        return new Claim(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue, corrects,
                listed, dueBy, deferredUntil, proofs, splitFrom, log, lateEntry, remindedOn, ref, tags, comments, batch, lines, addedSeq, isWaived, proofPhotos, held, shares, reviewAssignee);
    }

    /** This claim with the given count of photo proofs (the rest of its proofs are receipts). */
    public Claim withProofPhotos(int photos) {
        return new Claim(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue, corrects,
                listed, dueBy, deferredUntil, proofs, splitFrom, log, lateEntry, remindedOn, ref, tags, comments, batch, lines, addedSeq, waived, photos, held, shares, reviewAssignee);
    }

    /** This claim with the given held flag. */
    public Claim withHeld(boolean isHeld) {
        return new Claim(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue, corrects,
                listed, dueBy, deferredUntil, proofs, splitFrom, log, lateEntry, remindedOn, ref, tags, comments, batch, lines, addedSeq, waived, proofPhotos, isHeld, shares, reviewAssignee);
    }

    /** This claim with the given shares (its holders, in the order they were added). */
    public Claim withShares(java.util.List<ClaimShare> holders) {
        return new Claim(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue, corrects,
                listed, dueBy, deferredUntil, proofs, splitFrom, log, lateEntry, remindedOn, ref, tags, comments, batch, lines, addedSeq, waived, proofPhotos, held, holders, reviewAssignee);
    }

    /** This claim with the given review assignee (null: none). */
    public Claim withReviewAssignee(String assignee) {
        return new Claim(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue, corrects,
                listed, dueBy, deferredUntil, proofs, splitFrom, log, lateEntry, remindedOn, ref, tags, comments, batch, lines, addedSeq, waived, proofPhotos, held, shares, assignee);
    }

    /** How many of its proofs are receipts (every proof not a photo). */
    public int proofReceipts() {
        return proofs - proofPhotos;
    }

    /** This claim with the given comments. */
    public Claim withComments(java.util.List<String> written) {
        return new Claim(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue, corrects,
                listed, dueBy, deferredUntil, proofs, splitFrom, log, lateEntry, remindedOn, ref, tags, written, batch, lines, addedSeq, waived, proofPhotos, held, shares, reviewAssignee);
    }

    /** This claim with the given lines. */
    public Claim withLines(java.util.List<String> added) {
        return new Claim(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue, corrects,
                listed, dueBy, deferredUntil, proofs, splitFrom, log, lateEntry, remindedOn, ref, tags, comments, batch, added, addedSeq, waived, proofPhotos, held, shares, reviewAssignee);
    }


    /**
     * Whether this claim is deferred on the given today (yyyy-mm-dd): OPEN (or SETTLED while a statement
     * bound it) and deferred to a date after it, and not bound by a statement now. A deferred claim counts in
     * no total, is not overdue, cannot be settled and is not bound by a statement. While a statement binds
     * it the deferral waits: it takes effect once the binding ends (the statement cancelled, or the next
     * statement leaving it unbound).
     */
    public boolean deferredOn(String today) {
        return !stated && (ClaimStatus.OPEN.equals(status) || ClaimStatus.SETTLED.equals(status))
                && deferredUntil != null && deferredUntil.compareTo(today) > 0;
    }

    /** Whether this claim is a correction: a negative amount, due with no floor and no late charge. */
    public boolean correction() {
        return amount.startsWith("-");
    }
}
