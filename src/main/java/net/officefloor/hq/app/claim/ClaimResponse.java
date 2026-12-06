package net.officefloor.hq.app.claim;

import java.util.List;

/**
 * A claim as the screen shows it: the amount with two decimals, the date as yyyy-MM-dd, the status, the number
 * ("" when none) and the due fixed when it was settled ("" when none, so the screen works it out live)
 * and who opened it ("" when never opened), whether it is bound at its person's last statement and the
 * figure bound then ("" when none, "n/a" when it had none), and the number a correction corrects ("" for
 * any other claim), and its due-by (yyyy-MM-dd), fixed when it was created, and its status log
 * (one line per status it has had, oldest first), and the date it is deferred until ("" when never deferred),
 * and how many proofs it has, and the number of the claim it was split from ("" when none), and the user whose open
 * editor locks it ("" when it is not locked), and whether it is a late entry, and the last day it was reminded ("" when never), and its external reference ("" when none), and its tags (sorted, comma separated; "" when none), and the reason it was voided with ("" when none), and its comments (one line each, in the order written), and the number of the bulk-settle batch that settled it ("" when none), and its lines (one each, in the order added), and its added mark (which forward-only rates apply to it), and whether its late charge is waived, and how many of its proofs are receipts and how many photos, and whether it is held, and who holds shares of it, and the user its review is assigned to ("" when none).
 */
public record ClaimResponse(String id, String personId, String amount, String date, String note,
        String status, String number, String settledDue, String openedBy, boolean stated, String statedDue,
        String corrects, String dueBy, List<String> log, String deferredUntil, int proofs,
        String splitFrom, String lockedBy, boolean lateEntry, String reminded, String ref, String tags,
        String voidReason, List<String> comments, String batch, List<String> lines, long mark, boolean waived, int proofsReceipt, int proofsPhoto, boolean held,
        List<ShareShown> shares, String reviewAssigned) {

    /** One holder of a share of the claim: the person's id and their share with two decimals. */
    public record ShareShown(String personId, String share) {
    }

    public static ClaimResponse from(Claim c) {
        return from(c, List.of());
    }

    /** The claim as the screen shows it, with its status log lines, oldest first. */
    public static ClaimResponse from(Claim c, List<String> log) {
        return from(c, log, null);
    }

    /** The claim as the screen shows it, with its status log lines and the user holding its lock (null for none). */
    public static ClaimResponse from(Claim c, List<String> log, String lockedBy) {
        return from(c, log, lockedBy, null);
    }

    /** The claim as the screen shows it, with its status log, its lock holder and its void reason (null for none). */
    public static ClaimResponse from(Claim c, List<String> log, String lockedBy, String voidReason) {
        return from(c, log, lockedBy, voidReason, List.of());
    }

    /** The claim as the screen shows it, with its status log, lock holder, void reason and comment lines. */
    public static ClaimResponse from(Claim c, List<String> log, String lockedBy, String voidReason,
            List<String> comments) {
        return from(c, log, lockedBy, voidReason, comments, null);
    }

    /** As above, with the number of the bulk-settle batch that settled it (null for none). */
    public static ClaimResponse from(Claim c, List<String> log, String lockedBy, String voidReason,
            List<String> comments, Integer batch) {
        return new ClaimResponse(String.valueOf(c.id()), String.valueOf(c.personId()),
                Claim.money(c.amountCents()),
                c.date().toString(), c.note(), c.status().name(),
                c.number() == null ? "" : c.number(),
                c.settledDueCents() == null ? "" : Claim.money(c.settledDueCents()),
                c.openedBy() == null ? "" : c.openedBy(), c.stated(),
                !c.stated() ? "" : c.statedDueCents() == null ? "n/a" : Claim.money(c.statedDueCents()),
                c.corrects() == null ? "" : c.corrects(), c.dueBy().toString(), log,
                c.deferredUntil() == null ? "" : c.deferredUntil().toString(), c.proofs(),
                c.splitFrom() == null ? "" : c.splitFrom(), lockedBy == null ? "" : lockedBy,
                c.lateEntry(), c.remindedOn() == null ? "" : c.remindedOn().toString(),
                c.ref() == null ? "" : c.ref(), c.tags() == null ? "" : c.tags(),
                voidReason == null ? "" : voidReason, comments,
                batch == null ? "" : String.valueOf(batch), List.of(), c.addedMark(), c.waived(), c.proofs(), 0, c.held(), List.of(), "");
    }

    /** The same claim response with how many of its proofs are photos (the rest are receipts). */
    public ClaimResponse withPhotoProofs(int photos) {
        int photo = Math.max(0, Math.min(photos, proofs));
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref,
                tags, voidReason, comments, batch, lines, mark, waived, proofs - photo, photo, held, shares, reviewAssigned);
    }

    /** The same claim response with its lines (one each, {@code <label> <qty> x <unit>}, in the order added). */
    public ClaimResponse withLines(List<String> next) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref,
                tags, voidReason, comments, batch, next, mark, waived, proofsReceipt, proofsPhoto, held, shares, reviewAssigned);
    }

    /** The same claim response with its shares (the holders in the order added). */
    public ClaimResponse withShares(List<ClaimShares.Share> next) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref,
                tags, voidReason, comments, batch, lines, mark, waived, proofsReceipt, proofsPhoto, held,
                next.stream().map(h -> new ShareShown(String.valueOf(h.personId()), Claim.money(h.shareBp()))).toList(),
                reviewAssigned);
    }

    /** The same claim response with the user its review is assigned to (null or "" for none). */
    public ClaimResponse withReviewAssigned(String user) {
        return new ClaimResponse(id, personId, amount, date, note, status, number, settledDue, openedBy, stated,
                statedDue, corrects, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, reminded, ref,
                tags, voidReason, comments, batch, lines, mark, waived, proofsReceipt, proofsPhoto, held, shares,
                user == null ? "" : user);
    }
}
