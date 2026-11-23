package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;

/**
 * Move one claim to its next status when the stored status allows it; otherwise refuse (throw) before
 * writing anything. Shared by the single-claim status change and the bulk actions.
 */
public final class ClaimTransition {
    /** How many days after its settlement a steward may still void a SETTLED claim. */
    static final int VOID_SETTLED_DAYS = 7;

    private ClaimTransition() {
    }

    public static Claim apply(String claimId, ClaimStatusChange change,
            ClaimRepository claims, PersonRepository people, RateRepository rates, PeriodRepository periods,
            SettingsRepository settings, SheetRepository sheets, Audit audit, Rollup rollup, WatchRepository watches)
            throws ClaimNotFoundException, InvalidClaimException {
        return apply(claimId, change, claims, people, rates, periods, settings, sheets, audit, rollup, watches, false);
    }

    /**
     * As {@link #apply}, but when {@code judgedOnOriginal} the four-eyes rules (opener, last editor) and the proof rule
     * of a settle are not judged on this claim: the caller has judged them on the claim it was split off (a part-settle).
     */
    public static Claim apply(String claimId, ClaimStatusChange change,
            ClaimRepository claims, PersonRepository people, RateRepository rates, PeriodRepository periods,
            SettingsRepository settings, SheetRepository sheets, Audit audit, Rollup rollup, WatchRepository watches,
            boolean judgedOnOriginal)
            throws ClaimNotFoundException, InvalidClaimException {
        if (settings.isViewer(change.sheetId(), change.user())) {
            throw new InvalidClaimException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(change.sheetId())) {
            throw new InvalidClaimException(SettingsRepository.ARCHIVED_REFUSED);
        }
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        Rollup.Snapshot figures = rollup.snapshot(change.sheetId());
        // The late charge as of the sheet's today: part of the due, frozen in when the claim is settled.
        Dues.Late late = settings.late(change.sheetId(), sheets.find(change.sheetId()).orElseThrow().today());
        Claim before = claims.find(change.sheetId(), id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        ClaimStatus.Action action = change.action();
        if ((action == ClaimStatus.Action.OPEN || action == ClaimStatus.Action.SETTLE || action == ClaimStatus.Action.VOID)
                && !settings.permits(change.sheetId(), action.name().toLowerCase(Locale.ROOT), change.user())) {
            throw new InvalidClaimException("Your role may not " + action.name().toLowerCase(Locale.ROOT) + " a claim on this sheet");
        }
        if (action == ClaimStatus.Action.OPEN && action.from().contains(before.status())
                && settings.roleOf(change.sheetId(), change.user()) != Role.STEWARD) {
            // While a flag on the person is in force (the sheet's today on or before its until-date), only a steward opens their claims.
            Person flagged = people.find(change.sheetId(), before.personId()).orElse(null);
            if (flagged != null && flagged.flagged()) {
                throw new InvalidClaimException(flagged.name() + " is flagged (" + flagged.flagShown()
                        + "): only a steward can open their claims");
            }
        }
        ClosedPeriods.refuse(periods, change.sheetId(), before.periodDate());
        boolean reversing = action == ClaimStatus.Action.VOID && before.status() == ClaimStatus.SETTLED;
        if (reversing) {
            // Only a steward voids a SETTLED claim, and only within 7 days of its settlement (by the sheet's today).
            if (settings.roleOf(change.sheetId(), change.user()) != Role.STEWARD) {
                throw new InvalidClaimException("Only a steward can void a settled claim");
            }
            LocalDate today = sheets.find(change.sheetId()).orElseThrow().today();
            LocalDate settledOn = Dues.settledOn(before);
            if (settledOn == null || today.isAfter(settledOn.plusDays(VOID_SETTLED_DAYS))) {
                throw new InvalidClaimException("A settled claim can be voided only within " + VOID_SETTLED_DAYS
                        + " days of its settlement" + (settledOn == null ? "" : " on " + settledOn));
            }
        }
        if (action == ClaimStatus.Action.RESTORE && before.status() == ClaimStatus.DELETED) {
            // A deleted claim is restored only on the same sheet-today it was deleted.
            LocalDate today = sheets.find(change.sheetId()).orElseThrow().today();
            LocalDate deletedOn = Dues.lastOn(before, ClaimStatus.DELETED);
            if (deletedOn == null || !today.equals(deletedOn)) {
                throw new InvalidClaimException("A deleted claim can be restored only on the day it was deleted"
                        + (deletedOn == null ? "" : ", " + deletedOn));
            }
        }
        String voidReason = null;
        if (action == ClaimStatus.Action.VOID) {
            // While the sheet has void reasons, a claim is voided only with one chosen from them.
            java.util.List<String> reasons = settings.voidReasons(change.sheetId());
            if (change.reason() != null && !reasons.contains(change.reason())) {
                throw new InvalidClaimException("\"" + change.reason() + "\" is not one of the sheet's void reasons");
            }
            if (!reasons.isEmpty() && change.reason() == null) {
                throw new InvalidClaimException("Choose a reason to void the claim");
            }
            voidReason = change.reason();
        }
        // The status the claim goes to and the audit event: a clerk settling above the clerk limit sends it to PENDING.
        ClaimStatus to = action.to();
        String event = action.event();
        if (action == ClaimStatus.Action.SETTLE && before.deferred()) {
            throw new InvalidClaimException("A deferred claim cannot be settled until " + before.deferredUntil());
        }
        if (action == ClaimStatus.Action.SETTLE && before.status() == ClaimStatus.OPEN && !judgedOnOriginal
                && change.user().equals(before.openedBy())) {
            throw new InvalidClaimException("The user who opened a claim cannot settle it");
        }
        if (action == ClaimStatus.Action.SETTLE && before.status() == ClaimStatus.OPEN && !judgedOnOriginal
                && change.user().equals(claims.editedBy(change.sheetId(), id))) {
            throw new InvalidClaimException("The user who last edited a claim cannot settle it");
        }
        if ((action == ClaimStatus.Action.APPROVE || action == ClaimStatus.Action.REJECT)
                && before.status() == ClaimStatus.PENDING) {
            // The person's approver may approve or reject their PENDING claims as a steward may.
            String approver = people.find(change.sheetId(), before.personId()).map(Person::approver).orElse(null);
            if (settings.roleOf(change.sheetId(), change.user()) != Role.STEWARD && !change.user().equals(approver)) {
                throw new InvalidClaimException("Only a steward or the person's approver can " + action.name().toLowerCase(Locale.ROOT) + " a pending claim");
            }
            if (action == ClaimStatus.Action.APPROVE && change.user().equals(before.openedBy())) {
                throw new InvalidClaimException("The user who opened a claim cannot approve it");
            }
            if (action == ClaimStatus.Action.APPROVE && change.user().equals(claims.editedBy(change.sheetId(), id))) {
                throw new InvalidClaimException("The user who last edited a claim cannot approve it");
            }
        }
        if ((action == ClaimStatus.Action.SETTLE && before.status() == ClaimStatus.OPEN && !judgedOnOriginal)
                || (action == ClaimStatus.Action.APPROVE && before.status() == ClaimStatus.PENDING)) {
            refuseWithoutProof(change.sheetId(), before, people, rates, settings, late);
        }
        if (action == ClaimStatus.Action.OPEN && before.status() == ClaimStatus.DRAFT
                && (before.note() == null || before.note().isBlank())) {
            // A claim whose due is above the note threshold in force on its date cannot be opened with an empty note.
            BigDecimal threshold = settings.noteThreshold(change.sheetId(), before.date()).orElse(null);
            if (threshold != null) {
                Person person = people.find(change.sheetId(), before.personId()).orElseThrow();
                BigDecimal due = Dues.due(before, rates.findOn(change.sheetId(), person.gradeOn(before.date()), before.date(), before.id()).orElse(null),
                        settings.floor(change.sheetId()), late);
                if (due != null && due.compareTo(threshold) > 0) {
                    throw new InvalidClaimException("The claim's due " + due.setScale(2).toPlainString()
                            + " is above the note threshold " + threshold.toPlainString() + ": add a note first");
                }
            }
        }
        if (action == ClaimStatus.Action.SETTLE && before.status() == ClaimStatus.OPEN
                && settings.roleOf(change.sheetId(), change.user()) == Role.CLERK) {
            // A clerk settles only a claim whose due is at or below the clerk limit (a due of n/a is within any limit);
            // above it, the claim goes to PENDING a steward's approval.
            // The limit is the one in force on the claim's date: the person's grade's own limit then when one is set,
            // else the sheet's.
            Person person = people.find(change.sheetId(), before.personId()).orElseThrow();
            BigDecimal limit = settings.clerkLimit(change.sheetId(),
                    person.gradeOn(settings.today(change.sheetId())), before.date()).orElse(null);
            if (limit != null) {
                BigDecimal due = Dues.due(before, rates.findOn(change.sheetId(), person.gradeOn(before.date()), before.date(), before.id()).orElse(null),
                        settings.floor(change.sheetId()), late);
                if (due != null && due.compareTo(limit) > 0) {
                    to = ClaimStatus.PENDING;
                    event = "CLAIM_PENDING";
                }
            }
        }
        if (action == ClaimStatus.Action.REVIEW && before.status() == ClaimStatus.REVIEW
                && settings.roleOf(change.sheetId(), change.user()) != Role.STEWARD) {
            throw new InvalidClaimException("Only a steward can review a claim");
        }
        if (action == ClaimStatus.Action.OPEN && before.status() == ClaimStatus.DRAFT) {
            // A claim whose due is above the review threshold in force on its date goes to REVIEW instead of OPEN.
            BigDecimal threshold = settings.reviewThreshold(change.sheetId(), before.date()).orElse(null);
            if (threshold != null) {
                Person person = people.find(change.sheetId(), before.personId()).orElseThrow();
                BigDecimal due = Dues.due(before, rates.findOn(change.sheetId(), person.gradeOn(before.date()), before.date(), before.id()).orElse(null),
                        settings.floor(change.sheetId()), late);
                if (due != null && due.compareTo(threshold) > 0) {
                    to = ClaimStatus.REVIEW;
                    event = "CLAIM_REVIEW";
                }
            }
        }
        if ((action == ClaimStatus.Action.OPEN || action == ClaimStatus.Action.REVIEW) && action.from().contains(before.status())) {
            // The sheet's maximum of open claims lets a person have at most that many OPEN or PENDING claims.
            Integer max = settings.maxOpen(change.sheetId()).orElse(null);
            if (max != null && claims.countOpenOrPending(change.sheetId(), before.personId()) >= max) {
                throw new InvalidClaimException("The person already has " + max + " open or pending claims, the most the sheet allows");
            }
            // A period with a cap lets a person have at most that many OPEN or PENDING claims in it.
            var period = periods.on(change.sheetId(), before.periodDate()).orElse(null);
            if (period != null && period.cap() != null
                    && claims.countOpenOrPendingIn(change.sheetId(), before.personId(), period.from(), period.to()) >= period.cap()) {
                throw new InvalidClaimException("The person already has " + period.cap()
                        + " open or pending claims in the period " + period.name());
            }
        }
        if (!action.from().contains(before.status())
                || !claims.updateStatus(change.sheetId(), id, action.from(), to)) {
            throw new InvalidClaimException("A " + before.status() + " claim cannot be " + pastTense(action));
        }
        boolean settled = to == ClaimStatus.SETTLED;
        if (action == ClaimStatus.Action.SETTLE) {
            // settled one at a time: no batch (a bulk settle records its batch after this)
            claims.setSettleBatch(change.sheetId(), id, null);
        }
        if (action == ClaimStatus.Action.REVIEW) {
            // Reviewed: recorded, then opened (numbered only once settled); who opened it stays the user who sent it to review.
            Claim reviewed = claims.find(change.sheetId(), id).orElseThrow();
            audit.record(ClaimAudit.line(event, change.user(), people.find(change.sheetId(), reviewed.personId()).orElseThrow(), reviewed));
            event = ClaimStatus.Action.OPEN.event();
        } else if (action == ClaimStatus.Action.OPEN) {
            claims.setOpenedBy(change.sheetId(), id, change.user());
        } else if (settled) {
            // The due is fixed at settling (rounded half to even, like the live figure): amount times the rate in force for the person's grade on the claim's date (none when no rate applies), or its statement-bound figure.
            // An approved claim was PENDING, so it is fixed at its statement-bound figure when a statement binds it, else its live figure.
            // Settled as of a date: its due as it stood at the end of that day (worked out before the change).
            Person person = people.find(change.sheetId(), before.personId()).orElseThrow();
            BigDecimal due = change.on() != null ? change.dueOn()
                    : Dues.due(before, rates.findOn(change.sheetId(), person.gradeOn(before.date()), before.date(), before.id()).orElse(null),
                        settings.floor(change.sheetId()), late);
            claims.setSettledDue(change.sheetId(), id, due);
            if (before.number() == null) {
                // A claim is numbered when it is settled or approved: the next in its sequence by the date that places it now.
                assignNumber(change.sheetId(), id, before.periodDate(), claims, periods, settings, sheets);
            }
        } else if (voidReason != null) {
            claims.setVoidReason(change.sheetId(), id, voidReason);
        }
        ClaimLog.write(change.sheetId(), id, change.user(), claims, people, rates, settings, sheets);
        Claim claim = claims.find(change.sheetId(), id).orElseThrow();
        Person owner = people.find(change.sheetId(), claim.personId()).orElseThrow();
        String line = ClaimAudit.line(event, change.user(), owner, claim);
        if (settled) {
            line += " due=" + (claim.settledDue() == null ? "n/a" : claim.settledDue().toPlainString());
        } else if (reversing) {
            line += " reversed=" + (claim.settledDue() == null ? "n/a" : claim.settledDue().toPlainString());
        } else if (action == ClaimStatus.Action.REJECT) {
            line += " reason=" + change.reason();
        }
        if (voidReason != null) {
            line += " reason=" + voidReason;
        }
        if (settled && change.on() != null) {
            line += " on=" + change.on();
        }
        audit.record(line);
        if (settled) {
            Notify.watchers(change.user(), owner, claim, watches, audit);
        }
        rollup.record(change.sheetId(), change.user(), figures);
        return claim;
    }

    /**
     * Refuse settling an OPEN claim the way a settle judges the claim itself: by the user who opened it, by the user who
     * last edited it, or without the proof its due needs. A part-settle judges these on the original claim.
     */
    public static void judgeSettle(String sheetId, String user, Claim before, ClaimRepository claims,
            PersonRepository people, RateRepository rates, SettingsRepository settings, SheetRepository sheets)
            throws InvalidClaimException {
        if (user.equals(before.openedBy())) {
            throw new InvalidClaimException("The user who opened a claim cannot settle it");
        }
        if (user.equals(claims.editedBy(sheetId, before.id()))) {
            throw new InvalidClaimException("The user who last edited a claim cannot settle it");
        }
        Dues.Late late = settings.late(sheetId, sheets.find(sheetId).orElseThrow().today());
        refuseWithoutProof(sheetId, before, people, rates, settings, late);
    }

    private static void refuseWithoutProof(String sheetId, Claim before, PersonRepository people, RateRepository rates,
            SettingsRepository settings, Dues.Late late) throws InvalidClaimException {
        // A claim whose due is above the proof threshold in force on its date (its person's grade's own when one is
        // set, else the sheet's) needs a proof — and, while the sheet lists proof kinds, one of each kind listed — to be settled or approved
        // (checked before the clerk limit, so such a claim never goes to PENDING).
        Person person = people.find(sheetId, before.personId()).orElseThrow();
        BigDecimal threshold = settings.proofThreshold(sheetId, person.gradeOn(before.date()), before.date()).orElse(null);
        List<String> kinds = settings.proofKinds(sheetId);
        boolean missingKind = kinds.stream().anyMatch(k -> before.proofsOf(k) == 0);
        if (threshold != null && (before.proofs() == 0 || missingKind)) {
            BigDecimal due = Dues.due(before, rates.findOn(sheetId, person.gradeOn(before.date()), before.date(), before.id()).orElse(null),
                    settings.floor(sheetId), late);
            if (due != null && due.compareTo(threshold) > 0) {
                throw new InvalidClaimException("The claim's due " + due.setScale(2).toPlainString()
                        + " is above the proof threshold " + threshold.toPlainString()
                        + (kinds.isEmpty() ? ": add a proof first" : ": add a proof of each kind (" + String.join(", ", kinds) + ") first"));
            }
        }
    }

    /** Give a settled claim whose due-by is {@code date} the next number: in its period's sequence once period numbering is in force, else the sheet's. */
    public static void assignNumber(String sheetId, long id, LocalDate date, ClaimRepository claims, PeriodRepository periods,
            SettingsRepository settings, SheetRepository sheets) {
        LocalDate today = sheets.find(sheetId).orElseThrow().today();
        LocalDate from = settings.periodNumberingFrom(sheetId).orElse(null);
        if (from != null && !today.isBefore(from)) {
            claims.assignNextPeriodNumber(sheetId, id, periods.on(sheetId, date).map(p -> p.name()).orElse(null));
        } else {
            LocalDate on = date != null ? date : today;
            int start = settings.fiscalStartMonth(sheetId);
            claims.assignNextNumber(sheetId, id, on.getMonthValue() >= start ? on.getYear() : on.getYear() - 1);
        }
    }

    private static String pastTense(ClaimStatus.Action action) {
        return switch (action) {
            case OPEN -> "opened";
            case SETTLE -> "settled";
            case VOID -> "voided";
            case APPROVE -> "approved";
            case REJECT -> "rejected";
            case DELETE -> "deleted";
            case RESTORE -> "restored";
            case REVIEW -> "reviewed";
        };
    }
}
