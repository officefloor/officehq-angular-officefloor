package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.List;

/** A claim as the screen sees it: the amount with two decimals, the date as yyyy-mm-dd, the number
 * (null when it has none), and the due fixed when it was settled (null while its due is live), and who opened it (null until opened);
 * whether a statement binds it and the figure it binds it to (null when not stated, or bound with no figure);
 * the number of the settled claim a correction corrects (null for any other claim); and its due-by, yyyy-mm-dd, fixed when it was created;
 * and its status log, oldest first, one line per status it has had; and the date it was deferred until, yyyy-mm-dd (null when never deferred);
 * and the number of the open claim it was split off (null for any other claim); and the user whose open editor locks it (null for none);
 * and whether it is a late entry (added while its period was soft-closed);
 * and the last day, yyyy-mm-dd, a reminder was written for it (null when never reminded);
 * and its external reference (null for none);
 * and its tags, sorted and comma separated (null for none);
 * and its comments, in the order written, one line each: <user> on <date>: <text>;
 * and the number of the bulk-settle batch that settled it (null when it was not settled by one);
 * and its lines, in the order added, one each: <label> <qty> x <unit>;
 * and when it was added, a value of the sequence rates are saved by (a forward-only rate saved after it does not apply to it; null: every rate does);
 * and whether its late charge is waived;
 * and how many of its proofs are photos (the rest are receipts);
 * and whether it is held;
 * and the people holding a share of it, in the order shared;
 * and the user it is assigned to for review (null when never assigned). */
public record ClaimResponse(long id, long personId, String amount, String date, String note,
        String status, String number, String settledDue, String openedBy, boolean stated, String statedDue, String corrects,
        String dueBy, List<String> log, String deferredUntil, int proofs, String splitFrom, String lockedBy, boolean lateEntry, String reminded, String ref, String tags,
        List<String> comments, Integer batch, List<String> lines, Long seq, boolean waived, int proofPhotos, boolean held,
        List<ClaimShare> shares, String reviewAssigned) {

    /** The claim as locked by the user's open editor (null for none). */
    public ClaimResponse withLockedBy(String by) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue,
                corrects, dueBy, log, deferredUntil, proofs, splitFrom, by, lateEntry, reminded, ref, tags, comments, batch, lines, seq, waived, proofPhotos, held, shares, reviewAssigned);
    }

    /** The claim with the last day it was reminded (null for never). */
    public ClaimResponse withReminded(String on) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue,
                corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, on, ref, tags, comments, batch, lines, seq, waived, proofPhotos, held, shares, reviewAssigned);
    }

    /** The claim with the number of the bulk-settle batch that settled it (null for none). */
    public ClaimResponse withBatch(Integer settleBatch) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue,
                corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, comments, settleBatch, lines, seq, waived, proofPhotos, held, shares, reviewAssigned);
    }

    /** The claim with its comments (oldest first). */
    public ClaimResponse withComments(List<String> lines) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue,
                corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags,
                lines == null ? List.of() : lines, batch, this.lines, seq, waived, proofPhotos, held, shares, reviewAssigned);
    }

    /** The claim with its lines (in the order added). */
    public ClaimResponse withLines(List<String> claimLines) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue,
                corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, comments, batch,
                claimLines == null ? List.of() : claimLines, seq, waived, proofPhotos, held, shares, reviewAssigned);
    }

    /** The claim with when it was added (null: every rate applies). */
    public ClaimResponse withSeq(Long added) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue,
                corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, comments, batch,
                lines, added, waived, proofPhotos, held, shares, reviewAssigned);
    }

    /** The claim with whether its late charge is waived. */
    public ClaimResponse withWaived(boolean isWaived) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue,
                corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, comments, batch,
                lines, seq, isWaived, proofPhotos, held, shares, reviewAssigned);
    }

    /** The claim with how many of its proofs are photos. */
    public ClaimResponse withProofPhotos(int photos) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue,
                corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, comments, batch,
                lines, seq, waived, photos, held, shares, reviewAssigned);
    }

    /** The claim with the people holding a share of it (in the order shared). */
    public ClaimResponse withShares(List<ClaimShare> holders) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue,
                corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, comments, batch,
                lines, seq, waived, proofPhotos, held, holders == null ? List.of() : holders, reviewAssigned);
    }

    /** The claim with the user it is assigned to for review (null for none). */
    public ClaimResponse withReviewAssigned(String assignee) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue,
                corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref, tags, comments, batch,
                lines, seq, waived, proofPhotos, held, shares, assignee);
    }

    /** The claim with its status log, comments and lines as the store holds them. */
    public static ClaimResponse from(Claim claim, ClaimRepository repository) {
        java.time.LocalDate on = repository.remindedOn(claim.sheetId(), claim.id());
        return from(claim, repository.logOf(claim.sheetId(), claim.id())).withReminded(on == null ? null : on.toString())
                .withComments(repository.commentsOf(claim.sheetId(), claim.id()))
                .withBatch(repository.batchOf(claim.sheetId(), claim.id()))
                .withLines(repository.linesOf(claim.sheetId(), claim.id()))
                .withSeq(repository.addedSeqOf(claim.sheetId(), claim.id()))
                .withWaived(repository.waivedOn(claim.sheetId(), claim.id()) != null)
                .withProofPhotos(repository.proofCount(claim.sheetId(), claim.id(), ProofKind.PHOTO))
                .withShares(repository.sharesOf(claim.sheetId(), claim.id()))
                .withReviewAssigned(repository.reviewAssignedOf(claim.sheetId(), claim.id()));
    }

    /** The claim with no status log lines (as the audit reads it). */
    public static ClaimResponse from(Claim claim) {
        return from(claim, List.of());
    }

    public static ClaimResponse from(Claim claim, List<String> log) {
        return new ClaimResponse(claim.id(), claim.personId(), claim.amount().setScale(2).toPlainString(),
                claim.date().toString(), claim.note(), claim.status().name(), claim.number(),
                money(claim.settledDue()), claim.openedBy(), claim.stated(), money(claim.statedDue()), claim.corrects(),
                claim.dueBy().toString(), log, claim.deferredUntil() == null ? null : claim.deferredUntil().toString(), claim.proofs(),
                claim.splitFrom(), null, claim.lateEntry(), null, claim.ref(), claim.tags(), List.of(), null, List.of(), null, false, 0, claim.held(), List.of(), null);
    }

    private static String money(BigDecimal value) {
        return value == null ? null : value.setScale(2).toPlainString();
    }
}
