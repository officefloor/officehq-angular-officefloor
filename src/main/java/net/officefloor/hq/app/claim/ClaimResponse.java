package net.officefloor.hq.app.claim;

/**
 * A claim as the screen reads it: the amount with two decimals, the date as yyyy-mm-dd, and its
 * status (DRAFT, OPEN, PENDING, SETTLED or VOID), and its number (given when settled or approved and kept when voided;
 * null until then, as for a claim voided unsettled), and its due fixed when it was settled (two decimals; null while it is not settled, or
 * when it was settled with no rate, so the screen works it out from the rate in force), and who opened
 * it (null until opened), and whether its figure is bound by its person's last statement, with that
 * bound due, late charge included (two decimals; null when it was n/a then or it is not bound), and, for a correction (a
 * negative amount), the number of the SETTLED claim of the same person it corrects (null otherwise), and
 * its due-by (yyyy-mm-dd), fixed when it was created from the terms of its person's grade then, and its
 * status log: one line per status it has had, oldest first ("<STATUS> by <user> on <date> due=<due>"), and
 * the date (yyyy-mm-dd) it was deferred until (null when never deferred): while the sheet's today is
 * before it, an OPEN claim is deferred, and its proofs count, and, for a claim split off another, the
 * number of the claim it was split from (null otherwise), and who holds its editor lock (null: no one),
 * and whether it is a late entry: added while the period containing its due-by was soft-closed, and the
 * last sheet's today a reminder was written for it (yyyy-mm-dd; null: never reminded), and its external
 * reference (null: none), and its tags (sorted; empty: none), and every tag it has ever carried (sorted), and the void reason it was voided with (null: none), and its comments, in the order written
 * ("<user> on <date>: <text>"), and the number of the settle batch that settled it (null: none), and its lines, in the order added
 * ("<label> <qty> x <unit>"; empty: none), and whether a steward waived its late charge (a waived claim bears none), and how many of its proofs are photos
 * (the rest are receipts), and whether it is held (a held claim still counts in every total), and the people it is
 * shared with, each with their share, in the order shared, and the user its review is assigned to (null: no one).
 */
public record ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
        String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy,
        java.util.List<String> log, String deferredUntil, int proofs, String splitFrom, String lockedBy,
        boolean lateEntry, String reminded, String ref, java.util.List<String> tags, java.util.List<String> tagsUsed, String voidReason,
        java.util.List<String> comments, Integer batch, java.util.List<String> lines, boolean waived, int proofsPhoto, boolean held,
        java.util.List<ClaimShare> shares, String reviewAssigned) {

    /** A holder of a share of a claim: the person (id and name) and their share (percent, two decimals). */
    public record ClaimShare(long personId, String name, String share) {
    }

    public ClaimResponse {
        shares = shares == null ? java.util.List.of() : java.util.List.copyOf(shares);
        lines = lines == null ? java.util.List.of() : java.util.List.copyOf(lines);
        tags = tags == null ? java.util.List.of() : java.util.List.copyOf(tags);
        tagsUsed = tagsUsed == null ? java.util.List.of() : java.util.List.copyOf(tagsUsed);
        comments = comments == null ? java.util.List.of() : java.util.List.copyOf(comments);
    }

    /** A claim whose proofs are all receipts. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy,
            java.util.List<String> log, String deferredUntil, int proofs, String splitFrom, String lockedBy,
            boolean lateEntry, String reminded, String ref, java.util.List<String> tags, java.util.List<String> tagsUsed, String voidReason,
            java.util.List<String> comments, Integer batch, java.util.List<String> lines, boolean waived) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, dueBy,
                log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, tagsUsed, voidReason,
                comments, batch, lines, waived, 0);
    }

    /** A claim not held. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy,
            java.util.List<String> log, String deferredUntil, int proofs, String splitFrom, String lockedBy,
            boolean lateEntry, String reminded, String ref, java.util.List<String> tags, java.util.List<String> tagsUsed, String voidReason,
            java.util.List<String> comments, Integer batch, java.util.List<String> lines, boolean waived, int proofsPhoto) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, dueBy,
                log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, tagsUsed, voidReason,
                comments, batch, lines, waived, proofsPhoto, false, null, null);
    }

    /** A claim shared with no one. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy,
            java.util.List<String> log, String deferredUntil, int proofs, String splitFrom, String lockedBy,
            boolean lateEntry, String reminded, String ref, java.util.List<String> tags, java.util.List<String> tagsUsed, String voidReason,
            java.util.List<String> comments, Integer batch, java.util.List<String> lines, boolean waived, int proofsPhoto, boolean held) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, dueBy,
                log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, tagsUsed, voidReason,
                comments, batch, lines, waived, proofsPhoto, held, null, null);
    }

    /** The same claim with its share holders, in the order shared. */
    public ClaimResponse withShares(java.util.List<ClaimShare> holders) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref,
                tags, tagsUsed, voidReason, comments, batch, lines, waived, proofsPhoto, held, holders, reviewAssigned);
    }

    /** The same claim with the user its review is assigned to (null: no one). */
    public ClaimResponse withReviewAssigned(String user) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref,
                tags, tagsUsed, voidReason, comments, batch, lines, waived, proofsPhoto, held, shares, user);
    }

    /** The same claim, held or not. */
    public ClaimResponse withHeld(boolean h) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref,
                tags, tagsUsed, voidReason, comments, batch, lines, waived, proofsPhoto, h, shares, reviewAssigned);
    }

    /** How many of its proofs are receipts (every proof that is not a photo). */
    public int proofsReceipt() {
        return proofs - proofsPhoto;
    }

    /** The same claim with that many of its proofs photos. */
    public ClaimResponse withProofsPhoto(int photos) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref,
                tags, tagsUsed, voidReason, comments, batch, lines, waived, photos, held, shares, reviewAssigned);
    }

    /** A claim whose late charge was not waived. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy,
            java.util.List<String> log, String deferredUntil, int proofs, String splitFrom, String lockedBy,
            boolean lateEntry, String reminded, String ref, java.util.List<String> tags, java.util.List<String> tagsUsed, String voidReason,
            java.util.List<String> comments, Integer batch, java.util.List<String> lines) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, dueBy,
                log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, tagsUsed, voidReason,
                comments, batch, lines, false);
    }

    /** The same claim, waived or not. */
    public ClaimResponse withWaived(boolean w) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref,
                tags, tagsUsed, voidReason, comments, batch, lines, w, proofsPhoto, held, shares, reviewAssigned);
    }

    /** A claim whose lines are not read here. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy,
            java.util.List<String> log, String deferredUntil, int proofs, String splitFrom, String lockedBy,
            boolean lateEntry, String reminded, String ref, java.util.List<String> tags, java.util.List<String> tagsUsed, String voidReason,
            java.util.List<String> comments, Integer batch) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, dueBy,
                log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, tagsUsed, voidReason,
                comments, batch, null);
    }

    /** The same claim with its lines. */
    public ClaimResponse withLines(java.util.List<String> added) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref,
                tags, tagsUsed, voidReason, comments, batch, added, waived, proofsPhoto, held, shares, reviewAssigned);
    }

    /** A claim settled by no batch. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy,
            java.util.List<String> log, String deferredUntil, int proofs, String splitFrom, String lockedBy,
            boolean lateEntry, String reminded, String ref, java.util.List<String> tags, java.util.List<String> tagsUsed,
            String voidReason, java.util.List<String> comments) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, dueBy,
                log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, tagsUsed, voidReason,
                comments, null);
    }

    /** The same claim with the number of the settle batch that settled it (null: none). */
    public ClaimResponse withBatch(Integer number) {
        return new ClaimResponse(id, personId, amount, date, note, status, this.number, settledDue, openedBy, stated,
                statedDue, corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref,
                tags, tagsUsed, voidReason, comments, number, lines, waived, proofsPhoto, held, shares, reviewAssigned);
    }

    /** A claim whose comments are not read here. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy,
            java.util.List<String> log, String deferredUntil, int proofs, String splitFrom, String lockedBy,
            boolean lateEntry, String reminded, String ref, java.util.List<String> tags, java.util.List<String> tagsUsed,
            String voidReason) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, dueBy,
                log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, tagsUsed, voidReason, null);
    }

    /** The same claim with its comments. */
    public ClaimResponse withComments(java.util.List<String> lines) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref,
                tags, tagsUsed, voidReason, lines, batch, this.lines, waived, proofsPhoto, held, shares, reviewAssigned);
    }

    /** A claim voided with no reason (or not voided). */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy,
            java.util.List<String> log, String deferredUntil, int proofs, String splitFrom, String lockedBy,
            boolean lateEntry, String reminded, String ref, java.util.List<String> tags, java.util.List<String> tagsUsed) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, dueBy,
                log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, tagsUsed, null);
    }

    /** A claim with no tags. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy,
            java.util.List<String> log, String deferredUntil, int proofs, String splitFrom, String lockedBy,
            boolean lateEntry, String reminded, String ref) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, dueBy,
                log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, null, null);
    }

    /** A claim with no external reference. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy,
            java.util.List<String> log, String deferredUntil, int proofs, String splitFrom, String lockedBy,
            boolean lateEntry, String reminded) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, dueBy,
                log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, null);
    }

    /** A claim never reminded. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy,
            java.util.List<String> log, String deferredUntil, int proofs, String splitFrom, String lockedBy,
            boolean lateEntry) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, dueBy,
                log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, null);
    }

    /** A claim that is not a late entry. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy,
            java.util.List<String> log, String deferredUntil, int proofs, String splitFrom, String lockedBy) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, dueBy,
                log, deferredUntil, proofs, splitFrom, lockedBy, false);
    }

    /** A claim no one holds the editor lock of. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy,
            java.util.List<String> log, String deferredUntil, int proofs, String splitFrom) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, dueBy,
                log, deferredUntil, proofs, splitFrom, null);
    }

    /** A claim split off no other. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy,
            java.util.List<String> log, String deferredUntil, int proofs) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, dueBy,
                log, deferredUntil, proofs, null);
    }

    /** A claim with no proofs counted here. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy,
            java.util.List<String> log, String deferredUntil) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, dueBy,
                log, deferredUntil, 0);
    }

    /** A claim whose status log is not read here. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects, String dueBy) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, dueBy,
                java.util.List.of(), null);
    }

    /** The same claim with its status log. */
    public ClaimResponse withLog(java.util.List<String> lines) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, dueBy, lines == null ? java.util.List.of() : java.util.List.copyOf(lines), deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, tagsUsed, voidReason, comments, batch, this.lines, waived, proofsPhoto, held, shares, reviewAssigned);
    }

    /** A claim whose due-by is not known here. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue, String corrects) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects, null);
    }

    /** A claim that corrects nothing. */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, boolean stated, String statedDue) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, null);
    }

    /** A claim no statement has bound, correcting the claim numbered {@code corrects} (null: none). */
    public ClaimResponse(long id, long personId, String amount, String date, String note, String status, String number,
            String settledDue, String openedBy, String corrects) {
        this(id, personId, amount, date, note, status, number, settledDue, openedBy, false, null, corrects);
    }

    /**
     * Whether it is deferred on a date (the sheet's today): deferred until after that date, and not bound
     * by a statement (the deferral takes effect only once the binding ends: until then the claim counts
     * and can be settled); OPEN, or SETTLED while its statement held the deferral off.
     */
    public boolean deferredOn(java.time.LocalDate today) {
        return deferralPending(today) && !stated
                && (status.equals("OPEN") || status.equals("SETTLED"));
    }

    /** Whether it carries a deferral a date (the sheet's today) has not reached, whatever binds it. */
    public boolean deferralPending(java.time.LocalDate today) {
        return deferredUntil != null && today != null && today.isBefore(java.time.LocalDate.parse(deferredUntil));
    }

    /** Whether it is a correction: it names the settled claim it corrects (its amount is negative). */
    public boolean isCorrection() {
        return corrects != null;
    }
}
