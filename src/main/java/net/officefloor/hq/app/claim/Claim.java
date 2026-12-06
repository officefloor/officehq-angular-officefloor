package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/**
 * A claim a person on a sheet makes: an amount in cents (0 or more), a date, a note, its status, its number
 * (null when it has none) and the due fixed when it was settled, in cents (null when none was fixed) and
 * the user who opened it (null when it was never opened), and whether it is bound to the figure it had at its
 * person's last statement (stated) with that figure in cents (null when it had none), and, for a correction (a
 * negative amount), the number of the SETTLED claim of the same person it corrects (null for any other claim), and
 * its due-by, fixed when it was created (its date plus the terms in force on the day it was created — the sheet's today then — in
 * business days) and fixed again with those terms whenever a holiday is added on or before it (unless SETTLED or VOID), and
 * the date it is deferred until (null when it was never deferred), and how many proofs it has, and
 * the number of the claim it was split from (null when it was not split from one), and whether it was added
 * while its period was soft-closed (a late entry), and the last sheet-today it was reminded on (null when never),
 * and its external reference (null when none), and its tags (lower-cased, sorted, comma separated; null when none),
 * and its added mark (null: its own id; see {@link #addedMark()}), and whether a steward has waived its late charge
 * (a waived claim bears no late charge from then on, whatever its overdue state), and whether it is held (a held
 * claim counts in every total all the same, as a held person's claims do).
 */
public record Claim(long id, String sheetId, long personId, long amountCents, LocalDate date, String note,
        ClaimStatus status, String number, Long settledDueCents, String openedBy, boolean stated, Long statedDueCents,
        String corrects, LocalDate dueBy, LocalDate deferredUntil, int proofs,
        String splitFrom, boolean lateEntry, LocalDate remindedOn, String ref, String tags, Long mark, boolean waived, boolean held)
        implements java.io.Serializable {

    /** A claim whose added mark is its own id. */
    public Claim(long id, String sheetId, long personId, long amountCents, LocalDate date, String note,
            ClaimStatus status, String number, Long settledDueCents, String openedBy, boolean stated, Long statedDueCents,
            String corrects, LocalDate dueBy, LocalDate deferredUntil, int proofs,
            String splitFrom, boolean lateEntry, LocalDate remindedOn, String ref, String tags) {
        this(id, sheetId, personId, amountCents, date, note, status, number, settledDueCents, openedBy, stated,
                statedDueCents, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, remindedOn, ref, tags, null);
    }

    /** A claim whose late charge is not waived. */
    public Claim(long id, String sheetId, long personId, long amountCents, LocalDate date, String note,
            ClaimStatus status, String number, Long settledDueCents, String openedBy, boolean stated, Long statedDueCents,
            String corrects, LocalDate dueBy, LocalDate deferredUntil, int proofs,
            String splitFrom, boolean lateEntry, LocalDate remindedOn, String ref, String tags, Long mark) {
        this(id, sheetId, personId, amountCents, date, note, status, number, settledDueCents, openedBy, stated,
                statedDueCents, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, remindedOn, ref, tags, mark, false);
    }

    /** A claim that is not held. */
    public Claim(long id, String sheetId, long personId, long amountCents, LocalDate date, String note,
            ClaimStatus status, String number, Long settledDueCents, String openedBy, boolean stated, Long statedDueCents,
            String corrects, LocalDate dueBy, LocalDate deferredUntil, int proofs,
            String splitFrom, boolean lateEntry, LocalDate remindedOn, String ref, String tags, Long mark, boolean waived) {
        this(id, sheetId, personId, amountCents, date, note, status, number, settledDueCents, openedBy, stated,
                statedDueCents, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, remindedOn, ref, tags, mark, waived, false);
    }

    /** The same claim held (true) or released (false). */
    public Claim withHeld(boolean next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, number, settledDueCents, openedBy, stated, statedDueCents, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, remindedOn, ref, tags, mark, waived, next);
    }

    /** The same claim with its late charge waived. */
    public Claim withWaived() {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, number, settledDueCents, openedBy, stated, statedDueCents, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, remindedOn, ref, tags, mark, true, held);
    }

    /**
     * Where the claim stands among rate saves: its id, or, for a copy on a cloned sheet, that of the claim it copies.
     * A forward-only rate applies to it only when this is above the rate's forwardAfter (see Rate.forClaim).
     */
    public long addedMark() {
        return mark != null && mark > 0 ? mark : id;
    }

    /** The same claim in another status. */
    public Claim withStatus(ClaimStatus next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, next, number, settledDueCents, openedBy, stated, statedDueCents, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, remindedOn, ref, tags, mark, waived, held);
    }

    /** The same claim with another number (null for none). */
    public Claim withNumber(String next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, next, settledDueCents, openedBy, stated, statedDueCents, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, remindedOn, ref, tags, mark, waived, held);
    }

    /** The same claim with another fixed due (null for none). */
    public Claim withSettledDue(Long next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, number, next, openedBy, stated, statedDueCents, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, remindedOn, ref, tags, mark, waived, held);
    }

    /** The same claim opened by another user (null for none). */
    public Claim withOpenedBy(String next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, number, settledDueCents, next, stated, statedDueCents, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, remindedOn, ref, tags, mark, waived, held);
    }

    /** The same claim moved to another person, no longer bound to any statement figure. */
    public Claim withPerson(long next) {
        return new Claim(id, sheetId, next, amountCents, date, note, status, number, settledDueCents, openedBy, false, null, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, remindedOn, ref, tags, mark, waived, held);
    }

    /** The same claim on another date (its due-by stays as it was fixed). */
    public Claim withDate(LocalDate next) {
        return new Claim(id, sheetId, personId, amountCents, next, note, status, number, settledDueCents, openedBy, stated, statedDueCents, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, remindedOn, ref, tags, mark, waived, held);
    }

    /** The same claim due by another date. */
    public Claim withDueBy(LocalDate next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, number, settledDueCents, openedBy, stated, statedDueCents, corrects, next, deferredUntil, proofs, splitFrom, lateEntry, remindedOn, ref, tags, mark, waived, held);
    }

    /** The same claim with another proofs count. */
    public Claim withProofs(int next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, number, settledDueCents, openedBy, stated, statedDueCents, corrects, dueBy, deferredUntil, next, splitFrom, lateEntry, remindedOn, ref, tags, mark, waived, held);
    }

    /** The same claim with another amount, no longer bound to any statement figure. */
    public Claim withAmountUnbound(long next) {
        return new Claim(id, sheetId, personId, next, date, note, status, number, settledDueCents, openedBy, false, null, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, remindedOn, ref, tags, mark, waived, held);
    }

    /** The same claim reminded on another date. */
    public Claim withRemindedOn(LocalDate next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, number, settledDueCents, openedBy, stated, statedDueCents, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, next, ref, tags, mark, waived, held);
    }

    /** The same claim with other tags (null for none). */
    public Claim withTags(String next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, number, settledDueCents, openedBy, stated, statedDueCents, corrects, dueBy, deferredUntil, proofs, splitFrom, lateEntry, remindedOn, ref, next, mark, waived, held);
    }

    /** Whether the claim is a correction: its amount is negative. A correction has no floor and no late charge. */
    public boolean isCorrection() {
        return amountCents < 0;
    }

    /** Whether the claim corrects another (names the claim it corrects): it adds nothing to claimed. */
    public boolean correctsAnother() {
        return corrects != null && !corrects.isBlank();
    }

    /** Whether the claim counts toward claimed, due and every total: OPEN, PENDING and SETTLED do. */
    public boolean counts() {
        return status.isOpen() || status == ClaimStatus.SETTLED;
    }

    /**
     * The figure the claim shows, in cents: the due fixed when it was settled; else the figure bound at its
     * person's last statement (a PENDING claim too); else its live due ({@code live}, null when
     * no rate applies).
     */
    public Long figure(Long live) {
        if (frozen()) return settledDueCents;
        if (stated) return statedDueCents;
        return live;
    }

    /** Whether the claim has a due frozen at settling: SETTLED, or a settled claim since voided (which keeps it). */
    private boolean frozen() {
        return (status == ClaimStatus.SETTLED || status == ClaimStatus.VOID) && settledDueCents != null;
    }

    /** Whether the claim keeps a figure whatever the rates: one fixed at settling, or one bound at a statement. */
    public boolean keepsFigure() {
        return (status == ClaimStatus.SETTLED && settledDueCents != null)
                || (stated && statedDueCents != null);
    }

    /**
     * Whether the claim is deferred on {@code today}: it is OPEN (or SETTLED while it was bound) with a deferred-until
     * date after today, and not bound by a statement. Until then it counts in no total, is not overdue, cannot be
     * settled and is left unbound by a statement. A claim a statement has bound keeps counting (and can be settled)
     * while bound: its deferral takes effect only once the binding ends.
     */
    public boolean deferredOn(LocalDate today) {
        return (status == ClaimStatus.OPEN || status == ClaimStatus.SETTLED) && !stated && deferredUntil != null
                && today.isBefore(deferredUntil);
    }

    /** The same claim deferred until another date. */
    public Claim withDeferredUntil(LocalDate next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, number, settledDueCents, openedBy, stated, statedDueCents, corrects, dueBy, next, proofs, splitFrom, lateEntry, remindedOn, ref, tags, mark, waived, held);
    }

    /**
     * Whether the claim is overdue: it is OPEN or PENDING, not deferred, and its due-by (fixed when it was created)
     * plus {@code grace} days (those of its person's grade in force on its date, 0 for none) is before today.
     */
    public boolean overdue(LocalDate today, int grace) {
        return status.isOpen() && !deferredOn(today) && dueBy.plusDays(grace).isBefore(today);
    }

    /**
     * The claim's late charge in cents on its figure ({@code figure}, null for none): when it is overdue, for
     * each full 30 days it is overdue, the late percent (hundredths of a percent) in force on that boundary date
     * (its due-by plus the grace days {@code grace}, then plus 30, 60, 90 ... days, from {@code latePctOn}) of the
     * figure plus the charges of the boundaries before it (compounding), each rounded like due, added up; a
     * boundary whose percent is 0.00 adds nothing; else 0 (always 0 once waived). It follows the sheet's today,
     * except while the claim is bound by a statement: its bound figure already has the charge as shown then.
     */
    public long lateChargeCents(Long figure, LocalDate today, java.util.function.ToLongFunction<LocalDate> latePctOn,
            boolean halfUp, int grace) {
        if (figure == null || isCorrection() || waived || !overdue(today, grace)) return 0;
        LocalDate start = dueBy.plusDays(grace);
        long periods = java.time.temporal.ChronoUnit.DAYS.between(start, today) / 30;
        long total = 0;
        for (long k = 1; k <= periods; k++) {
            long bp = latePctOn.applyAsLong(start.plusDays(30 * k));
            if (bp != 0) total += dueCents(figure + total, bp, halfUp);
        }
        return total;
    }

    /**
     * The claim's due in cents: its figure ({@code figure}, null for none) raised first to at least the floor in
     * force on its date ({@code floorCents}), then, when it is OPEN, its late charge worked out on that floored
     * figure on top (a settled claim's due already has it frozen in). A settled claim's fixed due and a correction take no floor. A claim bound by a
     * statement (and not settled) shows its bound figure as it is: that is its due as shown at the statement, late
     * charge and floor included, and it no longer follows the sheet's today.
     */
    public Long dueWithCharge(Long figure, LocalDate today, java.util.function.ToLongFunction<LocalDate> latePctOn,
            long floorCents, boolean halfUp, int grace) {
        if (figure == null) return null;
        if (stated && !frozen()) return figure;
        if (isCorrection() || frozen()) return figure + lateChargeCents(figure, today, latePctOn, halfUp, grace);
        long floored = Math.max(figure, floorCents);
        return floored + lateChargeCents(floored, today, latePctOn, halfUp, grace);
    }

    /**
     * The date that decides how the claim rounds: for a correction, the date of the claim of the same person
     * it corrects (found among {@code sheetClaims}); else its own date.
     */
    public LocalDate roundingDate(java.util.List<Claim> sheetClaims) {
        if (corrects != null) {
            for (Claim c : sheetClaims) {
                if (c.personId == personId && corrects.equals(c.number)) return c.date;
            }
        }
        return date;
    }

    /**
     * Whether the claim's live figures round half up: its rounding date is before the sheet's policy date
     * ({@code policyDate}); on or after it they round half to even.
     */
    public boolean roundsHalfUp(java.util.List<Claim> sheetClaims, LocalDate policyDate) {
        return roundingDate(sheetClaims).isBefore(policyDate);
    }

    /**
     * Whether the claim's live figures round half up: by the rounding mode in force on its date ({@code mode}, see
     * SettingsRepository.ROUNDING_HALF_UP / ROUNDING_HALF_EVEN) when there is one; with none, by the policy date as
     * {@link #roundsHalfUp(java.util.List, LocalDate)}.
     */
    public boolean roundsHalfUp(java.util.List<Claim> sheetClaims, LocalDate policyDate, Long mode) {
        if (mode != null) return mode == net.officefloor.hq.app.setting.SettingsRepository.ROUNDING_HALF_UP;
        return roundsHalfUp(sheetClaims, policyDate);
    }

    /** Cents as money with two decimals, e.g. "12.50". */
    public static String money(long cents) {
        long abs = Math.abs(cents);
        return String.format("%s%d.%02d", cents < 0 ? "-" : "", abs / 100, abs % 100);
    }

    /**
     * What is due on an amount in cents at a rate in hundredths of a percent, rounded to the cent: half up
     * (a half goes away from zero) when {@code halfUp}, else half to even.
     */
    public static long dueCents(long amountCents, long basisPoints, boolean halfUp) {
        long product = amountCents * basisPoints;
        if (halfUp) {
            long abs = Math.abs(product);
            long q = abs / 10000L;
            if (abs % 10000L >= 5000) q++;
            return product < 0 ? -q : q;
        }
        long q = Math.floorDiv(product, 10000L);
        long r = Math.floorMod(product, 10000L);
        if (r > 5000 || (r == 5000 && q % 2 != 0)) q++;
        return q;
    }
}
