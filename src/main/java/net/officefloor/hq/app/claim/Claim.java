package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** A claim as stored: made by a person on a sheet. {@code settledDue} is the due fixed when settled, else null.
 *  {@code openedBy} is the user who opened it, else null. {@code stated} when its person's last statement bound it
 *  to {@code statedDue} (null: n/a).
 *  {@code corrects} is the number of the SETTLED claim a correction (a negative amount) corrects, else null.
 *  {@code listed} orders the claims newest first (taken when added, and again when reassigned to another person).
 *  {@code dueBy} is fixed when it is created: the terms-th business day (skipping weekends and the sheet's holidays) after its date, by the terms in force on the day it is created (the sheet's today then): its person's own then, else those of the grade they had then, else the sheet's; fixed again, by the same terms over the holidays then on the sheet, when a holiday on or before it is added while it is not SETTLED or VOID.
 *  {@code log} is its status log, oldest first: one "<STATUS> by <user> on <date> due=<due>" line per status it has had.
 *  {@code deferredUntil} is the date it was last deferred until (null: never); {@code deferred} is whether it is deferred now:
 *  OPEN (or SETTLED while a statement bound it), not bound by a statement now, and the sheet's today is before {@code deferredUntil}:
 *  a deferral of a bound claim takes effect only once the binding ends.
 *  {@code proofs} is how many proofs it carries. {@code splitFrom} is the number of the claim it was split from, else null.
 *  {@code lockedBy} is the user whose open editor locks it for everyone else, else null.
 *  {@code lateEntry} whether it was added while the period its due-by falls in was soft-closed.
 *  {@code remindedOn} the last sheet-today a reminder was written for it, else null.
 *  {@code ref} is its external reference (trimmed), else null.
 *  {@code tags} are its tags, lower-cased, sorted and comma separated ("a,b"), else null.
 *  {@code voidReason} is the reason it was voided with, from its sheet's list, else null.
 *  {@code comments} are its comments, oldest first: one "<user> on <date>: <text>" line each.
 *  {@code settleBatch} is the number of the bulk settle batch that settled it, else null (never, or settled one at a time).
 *  {@code lines} are its lines, in the order added: one "<label> <qty> x <unit>" each; with lines its amount is their total.
 *  {@code roundDate} is the date that decides how its figures round: the date of the claim a correction corrects, else its own.
 *  {@code waived} whether a steward waived its late charge: it bears none from then on.
 *  {@code photoProofs} how many of its proofs are photos; the rest of its proofs are receipts.
 *  {@code held} whether it is held: an open claim held (and not bound by a statement) counts in no live total.
 *  {@code shares} are the shares other people hold of its due, in the order added.
 *  {@code reviewAssignee} is the user a steward assigned it to review, else null. */
public record Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note, ClaimStatus status,
        String number, BigDecimal settledDue, String openedBy, boolean stated, BigDecimal statedDue, String corrects,
        LocalDate roundDate, long listed, LocalDate dueBy,
        List<String> log, LocalDate deferredUntil, boolean deferred, int proofs, String splitFrom,
        String lockedBy, boolean lateEntry, LocalDate remindedOn, String ref, String tags, String voidReason,
        List<String> comments, Integer settleBatch, List<String> lines, boolean waived, int photoProofs, boolean held,
        List<ClaimShare> shares, String reviewAssignee) {

    /** A claim assigned to no one for review. */
    public Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note, ClaimStatus status,
            String number, BigDecimal settledDue, String openedBy, boolean stated, BigDecimal statedDue, String corrects,
            LocalDate roundDate, long listed, LocalDate dueBy,
            List<String> log, LocalDate deferredUntil, boolean deferred, int proofs, String splitFrom,
            String lockedBy, boolean lateEntry, LocalDate remindedOn, String ref, String tags, String voidReason,
            List<String> comments, Integer settleBatch, List<String> lines, boolean waived, int photoProofs, boolean held,
            List<ClaimShare> shares) {
        this(id, sheetId, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects,
                roundDate, listed, dueBy, log, deferredUntil, deferred, proofs, splitFrom, lockedBy, lateEntry,
                remindedOn, ref, tags, voidReason, comments, settleBatch, lines, waived, photoProofs, held, shares, null);
    }

    /** A claim no one else holds a share of. */
    public Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note, ClaimStatus status,
            String number, BigDecimal settledDue, String openedBy, boolean stated, BigDecimal statedDue, String corrects,
            LocalDate roundDate, long listed, LocalDate dueBy,
            List<String> log, LocalDate deferredUntil, boolean deferred, int proofs, String splitFrom,
            String lockedBy, boolean lateEntry, LocalDate remindedOn, String ref, String tags, String voidReason,
            List<String> comments, Integer settleBatch, List<String> lines, boolean waived, int photoProofs, boolean held) {
        this(id, sheetId, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects,
                roundDate, listed, dueBy, log, deferredUntil, deferred, proofs, splitFrom, lockedBy, lateEntry,
                remindedOn, ref, tags, voidReason, comments, settleBatch, lines, waived, photoProofs, held, List.of());
    }

    /** A claim that is not held. */
    public Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note, ClaimStatus status,
            String number, BigDecimal settledDue, String openedBy, boolean stated, BigDecimal statedDue, String corrects,
            LocalDate roundDate, long listed, LocalDate dueBy,
            List<String> log, LocalDate deferredUntil, boolean deferred, int proofs, String splitFrom,
            String lockedBy, boolean lateEntry, LocalDate remindedOn, String ref, String tags, String voidReason,
            List<String> comments, Integer settleBatch, List<String> lines, boolean waived, int photoProofs) {
        this(id, sheetId, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects,
                roundDate, listed, dueBy, log, deferredUntil, deferred, proofs, splitFrom, lockedBy, lateEntry,
                remindedOn, ref, tags, voidReason, comments, settleBatch, lines, waived, photoProofs, false);
    }

    /** A claim with no photo proofs. */
    public Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note, ClaimStatus status,
            String number, BigDecimal settledDue, String openedBy, boolean stated, BigDecimal statedDue, String corrects,
            LocalDate roundDate, long listed, LocalDate dueBy,
            List<String> log, LocalDate deferredUntil, boolean deferred, int proofs, String splitFrom,
            String lockedBy, boolean lateEntry, LocalDate remindedOn, String ref, String tags, String voidReason,
            List<String> comments, Integer settleBatch, List<String> lines, boolean waived) {
        this(id, sheetId, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects,
                roundDate, listed, dueBy, log, deferredUntil, deferred, proofs, splitFrom, lockedBy, lateEntry,
                remindedOn, ref, tags, voidReason, comments, settleBatch, lines, waived, 0);
    }

    /** How many of its proofs are of a kind (receipt or photo). */
    public int proofsOf(String kind) {
        return "photo".equals(kind) ? photoProofs : "receipt".equals(kind) ? proofs - photoProofs : 0;
    }

    /** A claim whose late charge is not waived. */
    public Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note, ClaimStatus status,
            String number, BigDecimal settledDue, String openedBy, boolean stated, BigDecimal statedDue, String corrects,
            LocalDate roundDate, long listed, LocalDate dueBy,
            List<String> log, LocalDate deferredUntil, boolean deferred, int proofs, String splitFrom,
            String lockedBy, boolean lateEntry, LocalDate remindedOn, String ref, String tags, String voidReason,
            List<String> comments, Integer settleBatch, List<String> lines) {
        this(id, sheetId, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects,
                roundDate, listed, dueBy, log, deferredUntil, deferred, proofs, splitFrom, lockedBy, lateEntry,
                remindedOn, ref, tags, voidReason, comments, settleBatch, lines, false);
    }

    /** A claim with no lines. */
    public Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note, ClaimStatus status,
            String number, BigDecimal settledDue, String openedBy, boolean stated, BigDecimal statedDue, String corrects,
            LocalDate roundDate, long listed, LocalDate dueBy,
            List<String> log, LocalDate deferredUntil, boolean deferred, int proofs, String splitFrom,
            String lockedBy, boolean lateEntry, LocalDate remindedOn, String ref, String tags, String voidReason,
            List<String> comments, Integer settleBatch) {
        this(id, sheetId, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects,
                roundDate, listed, dueBy, log, deferredUntil, deferred, proofs, splitFrom, lockedBy, lateEntry,
                remindedOn, ref, tags, voidReason, comments, settleBatch, List.of());
    }

    /** A claim in no settle batch. */
    public Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note, ClaimStatus status,
            String number, BigDecimal settledDue, String openedBy, boolean stated, BigDecimal statedDue, String corrects,
            LocalDate roundDate, long listed, LocalDate dueBy,
            List<String> log, LocalDate deferredUntil, boolean deferred, int proofs, String splitFrom,
            String lockedBy, boolean lateEntry, LocalDate remindedOn, String ref, String tags, String voidReason,
            List<String> comments) {
        this(id, sheetId, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects,
                roundDate, listed, dueBy, log, deferredUntil, deferred, proofs, splitFrom, lockedBy, lateEntry,
                remindedOn, ref, tags, voidReason, comments, null);
    }

    /** A claim with no comments. */
    public Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note, ClaimStatus status,
            String number, BigDecimal settledDue, String openedBy, boolean stated, BigDecimal statedDue, String corrects,
            LocalDate roundDate, long listed, LocalDate dueBy,
            List<String> log, LocalDate deferredUntil, boolean deferred, int proofs, String splitFrom,
            String lockedBy, boolean lateEntry, LocalDate remindedOn, String ref, String tags, String voidReason) {
        this(id, sheetId, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects,
                roundDate, listed, dueBy, log, deferredUntil, deferred, proofs, splitFrom, lockedBy, lateEntry,
                remindedOn, ref, tags, voidReason, List.of());
    }

    /** A claim with no void reason. */
    public Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note, ClaimStatus status,
            String number, BigDecimal settledDue, String openedBy, boolean stated, BigDecimal statedDue, String corrects,
            LocalDate roundDate, long listed, LocalDate dueBy,
            List<String> log, LocalDate deferredUntil, boolean deferred, int proofs, String splitFrom,
            String lockedBy, boolean lateEntry, LocalDate remindedOn, String ref, String tags) {
        this(id, sheetId, personId, amount, date, note, status, number, settledDue, openedBy, stated, statedDue, corrects,
                roundDate, listed, dueBy, log, deferredUntil, deferred, proofs, splitFrom, lockedBy, lateEntry,
                remindedOn, ref, tags, null);
    }

    /** The date that decides the claim's period: its due-by as fixed at creation (its date when it has none). */
    public LocalDate periodDate() {
        return dueBy != null ? dueBy : date;
    }
}
