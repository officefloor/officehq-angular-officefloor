package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.Rollup;

/**
 * Moves one claim's status (open — to REVIEW above the review threshold —, review, settle, approve, reject, void, delete or restore) and writes its audit records; shared by the
 * single status change, the bulk open and the bulk settle. A refusal throws before anything is written.
 */
final class ClaimStatusChanger {
    private ClaimStatusChanger() {
    }

    static Claim change(String sheet, String user, String action, long id, ClaimStore store, PeriodStore periods,
            SettingsStore settings, Audit audit, Rollup rollup) throws InvalidClaimException {
        return change(sheet, user, action, null, id, store, periods, settings, audit, rollup);
    }

    static Claim change(String sheet, String user, String action, String reason, long id, ClaimStore store,
            PeriodStore periods, SettingsStore settings, Audit audit, Rollup rollup) throws InvalidClaimException {
        return change(sheet, user, action, reason, id, store, periods, settings, audit, rollup, false);
    }

    /** Throw the refusal the change would give, writing nothing; the claim as it stands when it would go through. */
    static Claim check(String sheet, String user, String action, long id, ClaimStore store, PeriodStore periods,
            SettingsStore settings, Rollup rollup) throws InvalidClaimException {
        return change(sheet, user, action, null, id, store, periods, settings, null, rollup, true);
    }

    private static Claim change(String sheet, String user, String action, String reason, long id, ClaimStore store,
            PeriodStore periods, SettingsStore settings, Audit audit, Rollup rollup, boolean checkOnly)
            throws InvalidClaimException {
        return change(sheet, user, action, reason, id, store, periods, settings, audit, rollup, checkOnly, false, null, null);
    }

    /** Settle (or another action, when {@code on} is null) as {@link #change}; a settle with a date {@code on} freezes the
     *  claim's due as the as-of view works it out for the end of that day, and its CLAIM_SETTLED line ends on=<date>. */
    static Claim change(String sheet, String user, String action, String reason, long id, ClaimStore store,
            PeriodStore periods, SettingsStore settings, Audit audit, Rollup rollup, LocalDate on,
            net.officefloor.hq.app.statement.SheetHistory history) throws InvalidClaimException {
        return change(sheet, user, action, reason, id, store, periods, settings, audit, rollup, false, false, on, history);
    }

    /** Refuse part-settling the OPEN claim as a settle of it would be refused: the role, the four-eyes rules and the
     *  proof rule, judged on the claim itself (the split's own checks are made by the split). */
    static void checkPartSettle(String sheet, String user, Claim claim, ClaimStore store, PeriodStore periods,
            SettingsStore settings, Rollup rollup) throws InvalidClaimException {
        permitted(sheet, user, "settle", "settle a claim", settings);
        if (user.equals(claim.openedBy()))
            throw new InvalidClaimException("You opened this claim; someone else must settle it.");
        if (user.equals(store.editedBy(sheet, claim.id())))
            throw new InvalidClaimException("You last edited this claim; someone else must settle it.");
        needsProof(sheet, claim, store, settings, rollup);
        // The new claim takes a due-by from the terms in force now; it must not fall in a closed period either.
        ClaimGuard.notClosed(periods, sheet, store.businessDaysAfter(sheet, java.time.LocalDate.parse(claim.date()),
                store.termsNow(sheet, claim.personId())));
    }

    /** Settle the claim just split off by a part-settle: as a settle, but the four-eyes and proof rules were judged
     *  on the original claim. */
    static Claim settleSplit(String sheet, String user, long id, ClaimStore store, PeriodStore periods,
            SettingsStore settings, Audit audit, Rollup rollup) throws InvalidClaimException {
        return change(sheet, user, "settle", null, id, store, periods, settings, audit, rollup, false, true, null, null);
    }

    private static Claim change(String sheet, String user, String action, String reason, long id, ClaimStore store,
            PeriodStore periods, SettingsStore settings, Audit audit, Rollup rollup, boolean checkOnly,
            boolean splitOff, LocalDate on, net.officefloor.hq.app.statement.SheetHistory history)
            throws InvalidClaimException {
        // A viewer changes nothing: a single change shows the error, a bulk one counts it as refused.
        if (settings.viewer(sheet, user)) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        ClaimGuard.notClosed(periods, sheet, claim);
        if ("resettle".equals(action)) {
            if (checkOnly) throw new InvalidClaimException("Unknown claim action.");
            return resettle(sheet, user, claim, store, settings, audit, rollup);
        }
        if (on != null && !"settle".equals(action))
            throw new InvalidClaimException("Only a settle takes a date.");
        String from = claim.status();
        String to;
        String event;
        Long asOfCents = null;
        switch (action) {
            case "open" -> {
                permitted(sheet, user, "open", "open a claim", settings);
                if (!"DRAFT".equals(from)) throw new InvalidClaimException("Only a draft claim can be opened.");
                // While the person's flag is in force only a steward may open their claims.
                java.time.LocalDate flagged = store.flaggedUntil(sheet, claim.personId(), store.today(sheet));
                if (flagged != null && !Role.STEWARD.equals(settings.role(sheet, user)))
                    throw new InvalidClaimException("This person is flagged until " + flagged
                            + "; only a steward can open their claims.");
                needsNote(sheet, claim, settings, rollup);
                withinCap(sheet, claim, store, periods);
                withinMaxOpen(sheet, claim, store, settings);
                boolean review = aboveReviewThreshold(sheet, claim, settings, rollup);
                to = review ? "REVIEW" : "OPEN";
                event = review ? "CLAIM_REVIEW" : "CLAIM_OPENED";
            }
            case "review" -> {
                if (!"REVIEW".equals(from)) throw new InvalidClaimException("Only a claim in review can be reviewed.");
                if (!Role.STEWARD.equals(settings.role(sheet, user)))
                    throw new InvalidClaimException("Only a steward can review a claim.");
                to = "OPEN";
                event = "CLAIM_OPENED";
            }
            case "settle" -> {
                permitted(sheet, user, "settle", "settle a claim", settings);
                if (!"OPEN".equals(from)) throw new InvalidClaimException("Only an open claim can be settled.");
                if (claim.deferredOn(store.today(sheet)))
                    throw new InvalidClaimException("The claim is deferred until " + claim.deferredUntil() + "; it cannot be settled yet.");
                if (!splitOff) {
                    if (user.equals(claim.openedBy()))
                        throw new InvalidClaimException("You opened this claim; someone else must settle it.");
                    if (user.equals(store.editedBy(sheet, id)))
                        throw new InvalidClaimException("You last edited this claim; someone else must settle it.");
                    needsProof(sheet, claim, store, settings, rollup);
                }
                // Settled as of a date: on or before the sheet's today, and the claim existed by the end of it.
                if (on != null) {
                    LocalDate today = store.today(sheet);
                    if (today == null || on.isAfter(today))
                        throw new InvalidClaimException("A claim cannot be settled as of a date after the sheet's today.");
                    Rollup.AsOfDue then = rollup.settleCentsAsOf(sheet, id, on, history);
                    if (then == null)
                        throw new InvalidClaimException("The claim did not exist on " + on + ".");
                    asOfCents = then.cents();
                }
                // A clerk settles only within the clerk limit in force on the claim's date (the person's grade's, else the sheet's); a due of n/a is within any limit.
                // Above it the claim goes PENDING, for a steward to approve or reject.
                boolean pending = false;
                if (!Role.STEWARD.equals(settings.role(sheet, user))) {
                    // the clerk limit in force on the claim's own date
                    Long limit = settings.clerkLimitFor(sheet, store.gradeOn(sheet, claim.personId(), store.today(sheet)),
                            claim.date() == null ? null : LocalDate.parse(claim.date()));
                    Long due = limit == null ? null : on != null ? asOfCents : rollup.settleCents(sheet, claim);
                    pending = due != null && due > limit;
                }
                to = pending ? "PENDING" : "SETTLED";
                event = pending ? "CLAIM_PENDING" : "CLAIM_SETTLED";
            }
            case "approve" -> {
                if (!"PENDING".equals(from)) throw new InvalidClaimException("Only a pending claim can be approved.");
                if (!Role.STEWARD.equals(settings.role(sheet, user)) && !user.equals(store.approver(sheet, claim.personId())))
                    throw new InvalidClaimException("Only a steward or the person's approver can approve a pending claim.");
                if (user.equals(claim.openedBy()))
                    throw new InvalidClaimException("You opened this claim; someone else must approve it.");
                if (user.equals(store.editedBy(sheet, id)))
                    throw new InvalidClaimException("You last edited this claim; someone else must approve it.");
                needsProof(sheet, claim, store, settings, rollup);
                to = "SETTLED";
                event = "CLAIM_APPROVED";
            }
            case "reject" -> {
                if (!"PENDING".equals(from)) throw new InvalidClaimException("Only a pending claim can be rejected.");
                if (!Role.STEWARD.equals(settings.role(sheet, user)) && !user.equals(store.approver(sheet, claim.personId())))
                    throw new InvalidClaimException("Only a steward or the person's approver can reject a pending claim.");
                reason = reason == null ? "" : reason.trim();
                if (reason.isEmpty()) throw new InvalidClaimException("Give a reason for the rejection.");
                to = "OPEN";
                event = "CLAIM_REJECTED";
            }
            case "void" -> {
                if ("SETTLED".equals(from)) {
                    settledVoidable(sheet, user, claim, store, settings);
                } else {
                    permitted(sheet, user, "void", "void a claim", settings);
                    if (!"DRAFT".equals(from) && !"OPEN".equals(from) && !"PENDING".equals(from) && !"REVIEW".equals(from))
                        throw new InvalidClaimException("Only a draft, open, pending, review or settled claim can be voided.");
                }
                // While the sheet has void reasons, a void needs one chosen from them.
                java.util.List<String> reasons = store.voidReasons(sheet);
                if (reasons.isEmpty()) {
                    reason = null;
                } else {
                    reason = reason == null ? "" : reason.trim();
                    if (reason.isEmpty()) throw new InvalidClaimException("Choose a reason to void the claim.");
                    if (!reasons.contains(reason))
                        throw new InvalidClaimException(reason + " is not one of the sheet's void reasons.");
                }
                to = "VOID";
                event = "CLAIM_VOIDED";
            }
            case "delete" -> {
                if (!"DRAFT".equals(from)) throw new InvalidClaimException("Only a draft claim can be deleted.");
                ClaimGuard.notLockedByOther(claim, user);
                to = "DELETED";
                event = "CLAIM_DELETED";
            }
            case "restore" -> {
                if (!"DELETED".equals(from)) throw new InvalidClaimException("Only a deleted claim can be restored.");
                String deletedOn = null;
                if (claim.log() != null)
                    for (ClaimLogEntry e : claim.log()) if ("DELETED".equals(e.status())) deletedOn = e.on();
                LocalDate today = store.today(sheet);
                if (deletedOn == null || today == null || !LocalDate.parse(deletedOn).equals(today))
                    throw new InvalidClaimException("A deleted claim can be restored only on the day it was deleted.");
                to = "DRAFT";
                event = "CLAIM_RESTORED";
            }
            default -> throw new InvalidClaimException("Unknown claim action.");
        }
        if (checkOnly) return claim;
        Rollup.Snapshot before = rollup.snapshot(sheet);
        // Only move from the status read, so a concurrent change by another user is refused.
        // Settling fixes the claim's due as it stands now; later rate changes do not alter it.
        // The late charge on the figure, as it stands on the sheet's today, is frozen in with it.
        Long fixed = null;
        if ("SETTLED".equals(to)) {
            fixed = on != null ? asOfCents : rollup.settleCents(sheet, claim);
        }
        boolean changed = "SETTLED".equals(to) ? (splitOff ? store.settleSplit(sheet, id, fixed) : store.settle(sheet, id, from, user, fixed))
                : "open".equals(action) ? store.open(sheet, id, user, to)
                : store.changeStatus(sheet, id, from, to);
        if (!changed)
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        // A claim settled (or rejected back to OPEN) one at a time is no longer marked with a settle batch;
        // the bulk settle marks the claims it settles afterwards.
        if ("settle".equals(action) || "reject".equals(action)) store.setBatch(sheet, id, null);
        if ("VOID".equals(to)) store.setVoidReason(sheet, id, reason);
        // Settling (or approving) numbers the claim, by the date that places it then; a claim numbered
        // before keeps its number; voiding keeps its number (never reused), carried on its audit line.
        String due = "SETTLED".equals(to) ? store.find(sheet, id).due() : claim.due();
        String number = claim.number();
        boolean numbers = "SETTLED".equals(to) && number == null;
        if (numbers) number = store.number(sheet, id, numberingSequence(sheet, store.find(sheet, id), periods, settings));
        String openedBy = "open".equals(action) ? user : claim.openedBy();
        Claim audited = new Claim(claim.id(), claim.personId(), claim.amount(), claim.date(), claim.note(), to,
                number, due, openedBy, claim.stated(), claim.statedDue(), claim.corrects(), claim.roundOn(), claim.dueBy(), claim.log(), claim.deferredUntil(), claim.proofs(), claim.splitFrom(), claim.lockedBy(), claim.lateEntry(), claim.remindedOn(), claim.ref(), claim.tags(), claim.comments(), claim.batch(), claim.lines(), claim.added(), claim.waived(), claim.statedWhole(), claim.photoProofs(), claim.held(), claim.shares(), claim.reviewUser());
        Claim moved = store.find(sheet, id);
        store.log(sheet, id, to, user, store.today(sheet), rollup.dueText(sheet, moved));
        Claim saved = store.find(sheet, id);
        String[] fields = audited.auditFields(store.personName(sheet, saved.personId()));
        if ("SETTLED".equals(to)) {
            fields = java.util.Arrays.copyOf(fields, fields.length + 1);
            fields[fields.length - 1] = "due=" + (due == null ? "n/a" : due);
            if (on != null) {
                fields = java.util.Arrays.copyOf(fields, fields.length + 1);
                fields[fields.length - 1] = "on=" + on;
            }
        } else if ("VOID".equals(to) && "SETTLED".equals(from)) {
            // The frozen figure leaves every total; the line says how much was reversed.
            fields = java.util.Arrays.copyOf(fields, fields.length + 1);
            fields[fields.length - 1] = "reversed=" + (claim.due() == null ? "n/a" : claim.due());
        } else if ("reject".equals(action)) {
            fields = java.util.Arrays.copyOf(fields, fields.length + 1);
            fields[fields.length - 1] = "reason=" + reason;
        }
        if ("VOID".equals(to) && reason != null) {
            fields = java.util.Arrays.copyOf(fields, fields.length + 1);
            fields[fields.length - 1] = "reason=" + reason;
        }
        // A reviewed claim is recorded as reviewed and then as opened.
        if ("review".equals(action))
            audit.change("CLAIM_REVIEWED", sheet, user, claim.auditFields(store.personName(sheet, saved.personId())));
        audit.change(event, sheet, user, fields);
        if ("SETTLED".equals(to)) notifyWatchers(sheet, user, saved, number, store, audit);
        rollup.audit(sheet, user, before);
        return saved;
    }

    /** Write one NOTIFY line per user watching the claim's person, in the order they started watching. */
    private static void notifyWatchers(String sheet, String user, Claim claim, String number, ClaimStore store,
            Audit audit) {
        String person = store.personName(sheet, claim.personId());
        for (String watcher : store.watchers(sheet, claim.personId()))
            audit.change("NOTIFY", sheet, user, "user=" + watcher, "person=" + person, "number=" + number);
    }

    /** Days after its settlement within which a steward may still void a settled claim. */
    static final int VOID_SETTLED_DAYS = 7;

    /** Refuse voiding a SETTLED claim unless the user is a steward and the sheet's today is no more than
     *  {@link #VOID_SETTLED_DAYS} days after the claim's settlement (its status log's last SETTLED date).
     *  A claim dated in a closed period is refused before this. */
    private static void settledVoidable(String sheet, String user, Claim claim, ClaimStore store,
            SettingsStore settings) throws InvalidClaimException {
        if (!Role.STEWARD.equals(settings.role(sheet, user)))
            throw new InvalidClaimException("Only a steward can void a settled claim.");
        String settledOn = null;
        if (claim.log() != null)
            for (ClaimLogEntry e : claim.log()) if ("SETTLED".equals(e.status())) settledOn = e.on();
        LocalDate today = store.today(sheet);
        if (settledOn == null || today == null
                || java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(settledOn), today) > VOID_SETTLED_DAYS)
            throw new InvalidClaimException("A settled claim can be voided only within " + VOID_SETTLED_DAYS
                    + " days of its settlement.");
    }

    /** Refuse the action when the user's role is not allowed it by the sheet's permission matrix. */
    private static void permitted(String sheet, String user, String action, String what, SettingsStore settings)
            throws InvalidClaimException {
        String refusal = settings.refusal(sheet, user, action, what);
        if (refusal != null) throw new InvalidClaimException(refusal);
    }

    /** Refuse settling or approving a claim with no proof while its due is above the proof threshold
     *  in force on its date (its person's grade's, on that date, when one is set, else the sheet's); a due of n/a is above no threshold.
     *  While the sheet's proof kinds are set, such a claim needs at least one proof of each listed kind. */
    private static void needsProof(String sheet, Claim claim, ClaimStore store, SettingsStore settings, Rollup rollup)
            throws InvalidClaimException {
        java.util.List<String> kinds = settings.proofKinds(sheet);
        if (kinds.isEmpty() && claim.proofs() > 0) return;
        if (!kinds.isEmpty() && kinds.stream().allMatch(k -> claim.proofsOf(k) > 0)) return;
        LocalDate date = LocalDate.parse(claim.date());
        Long threshold = settings.proofThresholdFor(sheet, store.gradeOn(sheet, claim.personId(), date), date);
        if (threshold == null) return;
        Long due = rollup.settleCents(sheet, claim);
        if (due != null && due > threshold)
            throw new InvalidClaimException(kinds.isEmpty()
                    ? "The claim's due is above the proof threshold; add a proof first."
                    : "The claim's due is above the proof threshold; it needs a proof of each kind: " + String.join(", ", kinds) + ".");
    }

    /** Refuse opening a claim in a period (the one holding its due-by) with a cap while its person already has
     *  that many OPEN or PENDING claims in the period. */
    /** Refuse opening a claim for a person who already holds the sheet's maximum of OPEN or PENDING claims. */
    private static void withinMaxOpen(String sheet, Claim claim, ClaimStore store, SettingsStore settings)
            throws InvalidClaimException {
        Integer max = settings.maxOpen(sheet);
        if (max == null) return;
        int held = store.openOrPending(sheet, claim.personId());
        if (held >= max)
            throw new InvalidClaimException("The person already has " + held
                    + " open or pending claims, the sheet's maximum of " + max + ".");
    }

    private static void withinCap(String sheet, Claim claim, ClaimStore store, PeriodStore periods)
            throws InvalidClaimException {
        net.officefloor.hq.app.period.Period period = periods.on(sheet, LocalDate.parse(claim.dueBy()));
        if (period == null || period.cap() == null) return;
        int held = store.openOrPendingBetween(sheet, claim.personId(), LocalDate.parse(period.from()),
                LocalDate.parse(period.to()));
        if (held >= period.cap())
            throw new InvalidClaimException("The person already has " + held + " open or pending claims in period "
                    + period.name() + ", its cap.");
    }

    /** True when the claim's due is above the review threshold in force on its date: opening it then
     *  sends it to REVIEW; a due of n/a is above no threshold. */
    private static boolean aboveReviewThreshold(String sheet, Claim claim, SettingsStore settings, Rollup rollup) {
        Long threshold = settings.reviewThresholdOn(sheet, LocalDate.parse(claim.date()));
        if (threshold == null) return false;
        Long due = rollup.settleCents(sheet, claim);
        return due != null && due > threshold;
    }

    /** Refuse opening a claim with an empty note while its due is above the note threshold in force
     *  on its date; a due of n/a is above no threshold. */
    private static void needsNote(String sheet, Claim claim, SettingsStore settings, Rollup rollup)
            throws InvalidClaimException {
        if (claim.note() != null && !claim.note().isBlank()) return;
        Long threshold = settings.noteThresholdOn(sheet, LocalDate.parse(claim.date()));
        if (threshold == null) return;
        Long due = rollup.settleCents(sheet, claim);
        if (due != null && due > threshold)
            throw new InvalidClaimException("The claim's due is above the note threshold; add a note first.");
    }

    /**
     * Re-settle a SETTLED claim, by a steward: freeze it again at the figure it would have today as an
     * open claim bound by no statement (today's rates, grades, floor and late charge), log a SETTLED line
     * and write CLAIM_RESETTLED with the old and new figures.
     */
    private static Claim resettle(String sheet, String user, Claim claim, ClaimStore store, SettingsStore settings,
            Audit audit, Rollup rollup) throws InvalidClaimException {
        if (!Role.STEWARD.equals(settings.role(sheet, user)))
            throw new InvalidClaimException("Only a steward can re-settle a claim.");
        if (!"SETTLED".equals(claim.status()))
            throw new InvalidClaimException("Only a settled claim can be re-settled.");
        long id = claim.id();
        Claim asOpen = new Claim(claim.id(), claim.personId(), claim.amount(), claim.date(), claim.note(), "OPEN",
                claim.number(), null, claim.openedBy(), false, null, claim.corrects(), claim.roundOn(), claim.dueBy(),
                claim.log(), claim.deferredUntil(), claim.proofs(), claim.splitFrom(), claim.lockedBy(), claim.lateEntry(), claim.remindedOn(), claim.ref(), claim.tags(), claim.comments(), claim.batch(), claim.lines(), claim.added(), claim.waived(), false, claim.photoProofs(), claim.held(), claim.shares(), claim.reviewUser());
        Long fixed = rollup.settleCents(sheet, asOpen);
        Rollup.Snapshot before = rollup.snapshot(sheet);
        if (!store.resettle(sheet, id, fixed))
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        Claim moved = store.find(sheet, id);
        store.log(sheet, id, "SETTLED", user, store.today(sheet), rollup.dueText(sheet, moved));
        Claim saved = store.find(sheet, id);
        String[] fields = claim.auditFields(store.personName(sheet, saved.personId()));
        fields = java.util.Arrays.copyOf(fields, fields.length + 2);
        fields[fields.length - 2] = "old=" + (claim.due() == null ? "n/a" : claim.due());
        fields[fields.length - 1] = "new=" + (saved.due() == null ? "n/a" : saved.due());
        audit.change("CLAIM_RESETTLED", sheet, user, fields);
        notifyWatchers(sheet, user, saved, claim.number(), store, audit);
        rollup.audit(sheet, user, before);
        return saved;
    }

    /** The sequence a settling claim is numbered in: null for the sheet-wide one (per fiscal year); while period
     *  numbering is on (its from-date set and on or before the sheet's today) the name of the period
     *  holding the claim's date, or "" when none does. */
    static String numberingSequence(String sheet, Claim claim, PeriodStore periods, SettingsStore settings) {
        if (!settings.periodNumberingOn(sheet)) return null;
        String period = periods.nameOn(sheet, LocalDate.parse(claim.dueBy()));
        return period == null ? "" : period;
    }
}
