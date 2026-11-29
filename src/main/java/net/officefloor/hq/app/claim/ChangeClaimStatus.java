package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Move a claim along its status: open (DRAFT to OPEN), settle (OPEN to SETTLED, or to PENDING when a
 * clerk settles a due above the clerk limit), approve (PENDING to SETTLED, by a steward other than the
 * opener), reject with a reason (PENDING back to OPEN, by a steward) or void (DRAFT, OPEN or PENDING to
 * VOID; a voided claim keeps its number). Opening a claim whose due is above the review threshold in force on its
 * date sends it to REVIEW (unnumbered, in no total) instead; a steward's review makes it OPEN (still unnumbered: a claim is numbered when it is settled or approved). A SETTLED claim may be voided only by a steward, within 7 days
 * of its settlement (the status log's SETTLED date) by the sheet's today; delete (DRAFT to DELETED, counted
 * nowhere) and restore (DELETED back to DRAFT, only on the sheet's today it was deleted); its frozen figure is reversed out
 * of every total and audited as reversed=. A change that is not allowed is refused and writes nothing.
 */
public class ChangeClaimStatus {
    public void change(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimStatusRequest request, ClaimRepository claims, PeriodRepository periods, SettingRepository settings, Audit audit, Rollup rollup,
            WatchRepository watches, ChangeHistory history, SheetRepository sheets,
            ObjectResponse<ClaimResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        String action = request == null || request.action() == null ? "" : request.action().trim();
        long cid;
        try {
            cid = Long.parseLong(claimId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such claim.");
        }
        String reason = request == null ? null : request.reason();
        String onText = request == null || request.on() == null ? "" : request.on().trim();
        AsOfFigure asOf = null;
        if (action.equals("settle") && !onText.isEmpty()) {
            settings.refuseViewer(id, by);
            LocalDate on;
            try {
                on = LocalDate.parse(onText);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetException("Enter the settle date as yyyy-mm-dd.");
            }
            LocalDate today = sheets.today(id);
            if (today == null) throw new InvalidSheetException("Load the sheet first.");
            if (on.isAfter(today))
                throw new InvalidSheetException("A claim cannot be settled as of a date after the sheet's today ("
                        + today + ").");
            long claim = cid;
            String due = history.asOf(id, on, jdbc -> {
                SheetRepository s = new SheetRepository(jdbc);
                PersonRepository p = new PersonRepository(jdbc);
                ClaimRepository c = new ClaimRepository(jdbc);
                SettingRepository st = new SettingRepository(jdbc);
                return new Rollup(s, p, c, new RateRepository(jdbc), st,
                        new net.officefloor.hq.app.pool.PoolRepository(jdbc), audit).dueText(id, claim);
            });
            if (due == null) throw new InvalidSheetException("The claim was not on the sheet on " + on + ".");
            asOf = new AsOfFigure(on, "n/a".equals(due) ? null : new BigDecimal(due));
        }
        response.send(apply(id, by, cid, action, reason, claims, periods, settings, audit, rollup, watches, false, null,
                asOf));
    }

    /** Apply one status change with no reason (open, settle or void). */
    static ClaimResponse apply(String id, String by, long cid, String action, ClaimRepository claims,
            PeriodRepository periods, SettingRepository settings, Audit audit, Rollup rollup, WatchRepository watches)
            throws InvalidSheetException {
        return apply(id, by, cid, action, null, claims, periods, settings, audit, rollup, watches);
    }

    /**
     * Check, writing nothing, that one status change with no reason would go through; throws the refusal
     * it would give otherwise.
     */
    static void check(String id, String by, long cid, String action, ClaimRepository claims,
            PeriodRepository periods, SettingRepository settings, Audit audit, Rollup rollup, WatchRepository watches)
            throws InvalidSheetException {
        apply(id, by, cid, action, null, claims, periods, settings, audit, rollup, watches, true, null);
    }

    static ClaimResponse apply(String id, String by, long cid, String action, String reason, ClaimRepository claims,
            PeriodRepository periods, SettingRepository settings, Audit audit, Rollup rollup, WatchRepository watches)
            throws InvalidSheetException {
        return apply(id, by, cid, action, reason, claims, periods, settings, audit, rollup, watches, false, null);
    }

    /**
     * Settle a claim with the four-eyes rules and the proof rule judged on another claim (the original a
     * part was split off for a part-settle), not on the claim settled.
     */
    /** A settle as of a past date: the date and the claim's due as it stood at the end of it (null: n/a). */
    private record AsOfFigure(LocalDate on, BigDecimal due) {
    }

    static ClaimResponse settleJudgedOn(String id, String by, long cid, ClaimResponse judged, ClaimRepository claims,
            PeriodRepository periods, SettingRepository settings, Audit audit, Rollup rollup, WatchRepository watches)
            throws InvalidSheetException {
        return apply(id, by, cid, "settle", null, claims, periods, settings, audit, rollup, watches, false, judged);
    }

    /**
     * Refuse, writing nothing, when the four-eyes rules or the proof rule would refuse the user settling the
     * claim.
     */
    static void checkSettleRules(String id, String by, ClaimResponse claim, ClaimRepository claims,
            SettingRepository settings, Rollup rollup) throws InvalidSheetException {
        long cid = claim.id();
        // Four eyes: the one who opened a claim cannot settle it.
        if (by.equals(claim.openedBy()))
            throw new InvalidSheetException("You opened this claim, so someone else must settle it.");
        if (by.equals(claims.editedBy(id, cid)))
            throw new InvalidSheetException("You last edited this claim, so someone else must settle it.");
        requireProof(id, "settle", claim, dueNow(id, claim, claims, settings, rollup), claims, settings);
    }

    /**
     * A claim whose due is above the proof threshold in force on its date needs a proof to be settled
     * or approved; while the sheet's proof kinds are set, at least one proof of each listed kind.
     */
    private static void requireProof(String id, String action, ClaimResponse claim, BigDecimal dueNow,
            ClaimRepository claims, SettingRepository settings) throws InvalidSheetException {
        List<String> proofKinds = settings.proofKinds(id);
        boolean missingKind = proofKinds.stream().anyMatch(k -> ("photo".equals(k) ? claim.proofsPhoto() : claim.proofsReceipt()) == 0);
        if (dueNow != null && (claim.proofs() == 0 || missingKind)) {
            BigDecimal threshold = settings.proofThresholdOn(id,
                    claims.gradeOf(id, claim.personId(), java.time.LocalDate.parse(claim.date())),
                    java.time.LocalDate.parse(claim.date()));
            if (threshold != null && dueNow.compareTo(threshold) > 0) {
                String when = action.equals("settle") ? "settled" : "approved";
                if (claim.proofs() == 0)
                    throw new InvalidSheetException("The claim's due is above the proof threshold (" + threshold.toPlainString()
                            + "): add a proof before it is " + when + ".");
                throw new InvalidSheetException("The claim's due is above the proof threshold (" + threshold.toPlainString()
                        + "): add a proof of each kind (" + String.join(", ", proofKinds) + ") before it is " + when + ".");
            }
        }
    }

    /**
     * Apply one status change to one claim of a sheet, returning the changed claim; a change that is
     * not allowed throws before anything is written (to the store or the audit file).
     */
    private static ClaimResponse apply(String id, String by, long cid, String action, String reason, ClaimRepository claims,
            PeriodRepository periods, SettingRepository settings, Audit audit, Rollup rollup, WatchRepository watches,
            boolean checkOnly, ClaimResponse judged) throws InvalidSheetException {
        return apply(id, by, cid, action, reason, claims, periods, settings, audit, rollup, watches, checkOnly, judged, null);
    }

    private static ClaimResponse apply(String id, String by, long cid, String action, String reason, ClaimRepository claims,
            PeriodRepository periods, SettingRepository settings, Audit audit, Rollup rollup, WatchRepository watches,
            boolean checkOnly, ClaimResponse judged, AsOfFigure asOf) throws InvalidSheetException {
        settings.refuseViewer(id, by);
        if (action.equals("resettle")) return resettle(id, by, cid, claims, periods, settings, audit, rollup, watches);
        List<String> from;
        String to;
        String event;
        switch (action) {
            case "open" -> {
                from = List.of("DRAFT");
                to = "OPEN";
                event = "CLAIM_OPENED";
            }
            case "settle" -> {
                from = List.of("OPEN");
                to = "SETTLED";
                event = "CLAIM_SETTLED";
            }
            case "review" -> {
                from = List.of("REVIEW");
                to = "OPEN";
                event = "CLAIM_OPENED";
            }
            case "void" -> {
                from = List.of("DRAFT", "OPEN", "PENDING", "SETTLED", "REVIEW");
                to = "VOID";
                event = "CLAIM_VOIDED";
            }
            case "approve" -> {
                from = List.of("PENDING");
                to = "SETTLED";
                event = "CLAIM_APPROVED";
            }
            case "reject" -> {
                from = List.of("PENDING");
                to = "OPEN";
                event = "CLAIM_REJECTED";
            }
            case "delete" -> {
                from = List.of("DRAFT");
                to = "DELETED";
                event = "CLAIM_DELETED";
            }
            case "restore" -> {
                from = List.of("DELETED");
                to = "DRAFT";
                event = "CLAIM_RESTORED";
            }
            default -> throw new InvalidSheetException("Unknown status change.");
        }
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        periods.requireOpen(id, ClaimRepository.dueByOf(claim));
        if (!from.contains(claim.status()))
            throw new InvalidSheetException("A " + claim.status() + " claim cannot be " + switch (action) {
                case "open" -> "opened";
                case "settle" -> "settled";
                case "approve" -> "approved";
                case "reject" -> "rejected";
                case "delete" -> "deleted";
                case "restore" -> "restored";
                case "review" -> "reviewed";
                default -> "voided";
            } + ".");
        if (action.equals("settle") && claim.deferredOn(claims.today(id)))
            throw new InvalidSheetException("The claim is deferred until " + claim.deferredUntil() + ": it cannot be settled before then.");
        // A deleted claim can be restored only on the sheet's today it was deleted.
        if (action.equals("restore")) {
            java.time.LocalDate deletedOn = claims.lastLoggedOn(id, cid, "DELETED");
            java.time.LocalDate today = claims.today(id);
            if (deletedOn == null || today == null || !today.equals(deletedOn))
                throw new InvalidSheetException("A deleted claim can only be restored on the day it was deleted.");
            // A restored correction counts again: it may not exceed what remains of the claim it corrects.
            if (claim.corrects() != null) {
                ClaimResponse corrected = claims.findByNumber(id, claim.corrects());
                if (corrected != null)
                    ClaimFields.withinRemaining(id, corrected, new java.math.BigDecimal(claim.amount()), cid, claims);
            }
        }
        boolean steward = "steward".equals(settings.role(id, by));
        // While the person's flag is in force, only a steward may open a claim of theirs.
        if (action.equals("open") && !steward && claims.personFlagged(id, claim.personId()))
            throw new InvalidSheetException("The person is flagged: only a steward can open their claim.");
        // The sheet's maximum of open claims: a person already holding that many OPEN or PENDING claims
        // cannot have another opened.
        if (action.equals("open")) {
            Integer maxOpen = settings.maxOpen(id);
            if (maxOpen != null && claims.openOrPendingOf(id, claim.personId()) >= maxOpen)
                throw new InvalidSheetException("The person already has " + maxOpen
                        + " open or pending claims, the most the sheet allows.");
        }
        if (SettingRepository.PERM_ACTIONS.contains(action) && !settings.allowed(id, action, by))
            throw new InvalidSheetException("Your role may not " + action + " a claim.");
        String why = reason == null ? "" : reason.trim();
        boolean reversing = action.equals("void") && claim.status().equals("SETTLED");
        if (reversing) {
            if (!steward) throw new InvalidSheetException("Only a steward can void a settled claim.");
            java.time.LocalDate settledOn = claims.lastLoggedOn(id, cid, "SETTLED");
            java.time.LocalDate today = claims.today(id);
            if (settledOn == null || today == null || today.isBefore(settledOn) || today.isAfter(settledOn.plusDays(7)))
                throw new InvalidSheetException("A settled claim can only be voided within 7 days of its settlement.");
        }
        if (action.equals("review") && !steward)
            throw new InvalidSheetException("Only a steward can review a claim.");
        if (action.equals("approve") || action.equals("reject")) {
            // The person's approver may approve or reject their PENDING claims as a steward may.
            if (!steward && !by.equals(claims.personApprover(id, claim.personId())))
                throw new InvalidSheetException("Only a steward or the person's approver can " + action + " a pending claim.");
            // Four eyes: the one who opened a claim cannot approve it.
            if (action.equals("approve") && by.equals(claim.openedBy()))
                throw new InvalidSheetException("You opened this claim, so another steward must approve it.");
            if (action.equals("approve") && by.equals(claims.editedBy(id, cid)))
                throw new InvalidSheetException("You last edited this claim, so another steward must approve it.");
            if (action.equals("reject") && why.isEmpty())
                throw new InvalidSheetException("Enter a reason to reject the claim.");
        }
        // While the sheet has void reasons, a void needs one of them; with none, no reason is kept.
        String voidReason = null;
        if (action.equals("void")) {
            List<String> voidReasons = claims.voidReasons(id);
            if (!voidReasons.isEmpty()) {
                if (why.isEmpty()) throw new InvalidSheetException("Choose a void reason.");
                if (!voidReasons.contains(why)) throw new InvalidSheetException("That void reason is not on the list.");
                voidReason = why;
            }
        }
        // Four eyes: the one who opened a claim cannot settle it (judged on the original for a part-settle).
        if (action.equals("settle") && judged != null) checkSettleRules(id, by, judged, claims, settings, rollup);
        if (action.equals("settle") && judged == null && by.equals(claim.openedBy()))
            throw new InvalidSheetException("You opened this claim, so someone else must settle it.");
        if (action.equals("settle") && judged == null && by.equals(claims.editedBy(id, cid)))
            throw new InvalidSheetException("You last edited this claim, so someone else must settle it.");
        // A clerk settling a claim whose due is above the clerk limit sends it to PENDING for a steward
        // (n/a is within any limit).
        BigDecimal dueNow = action.equals("settle") || action.equals("approve")
                ? (asOf != null && action.equals("settle") ? asOf.due() : dueNow(id, claim, claims, settings, rollup)) : null;
        // A claim whose due is above the proof threshold in force on its date needs a proof to be settled
        // or approved; refused before the clerk limit is considered.
        // While the sheet's proof kinds are set, such a claim needs at least one proof of each listed kind.
        if (dueNow != null && judged == null) requireProof(id, action, claim, dueNow, claims, settings);
        // A claim whose due is above the note threshold in force on its date cannot be opened with an empty note.
        if (action.equals("open") && (claim.note() == null || claim.note().trim().isEmpty())) {
            BigDecimal threshold = settings.noteThresholdOn(id, java.time.LocalDate.parse(claim.date()));
            BigDecimal due = threshold == null ? null : dueNow(id, claim, claims, settings, rollup);
            if (due != null && due.compareTo(threshold) > 0)
                throw new InvalidSheetException("The claim's due is above the note threshold (" + threshold.toPlainString()
                        + "): enter a note before it is opened.");
        }
        // A claim whose due is above the review threshold in force on its date goes to REVIEW when opened:
        // unnumbered and counted in no total until a steward reviews it.
        boolean toReview = false;
        if (action.equals("open")) {
            BigDecimal threshold = settings.reviewThresholdOn(id, java.time.LocalDate.parse(claim.date()));
            BigDecimal due = threshold == null ? null : dueNow(id, claim, claims, settings, rollup);
            if (due != null && due.compareTo(threshold) > 0) {
                to = "REVIEW";
                event = "CLAIM_REVIEW";
                toReview = true;
            }
        }
        if (action.equals("settle") && !steward) {
            java.time.LocalDate today = settings.today(id);
            // the clerk limit in force on the claim's own date
            BigDecimal limit = settings.clerkLimitOn(id,
                    today == null ? null : claims.gradeOf(id, claim.personId(), today),
                    java.time.LocalDate.parse(claim.date()));
            if (limit != null && dueNow != null && dueNow.compareTo(limit) > 0) {
                to = "PENDING";
                event = "CLAIM_PENDING";
            }
        }
        // A period capping open claims per person refuses one more OPEN or PENDING claim of the person in it.
        if ((action.equals("open") && !toReview) || action.equals("review")) periods.requireUnderCap(id, claim.personId(), ClaimRepository.dueByOf(claim));
        boolean settling = to.equals("SETTLED");
        String personName = claims.personName(id, claim.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        if (checkOnly) return claim;
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        if (!claims.changeStatus(id, cid, from, to))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        // Settling (or approving) fixes the due as it stands: the bound figure (else live at the grade's
        // rate in force on the claim's date; a PENDING claim is bound like any other) with its
        // floor, then the late charge on the floored figure, frozen in; with no figure it stays live (n/a until a rate is set).
        BigDecimal settledDue = claim.settledDue() == null ? null : new BigDecimal(claim.settledDue());
        if (settling) {
            settledDue = dueNow;
            claims.setSettledDue(id, cid, settledDue);
        }
        // Numbered only once the status change went through, so a refused settle uses no number.
        String number = claim.number();
        String auditNumber = number;
        String openedBy = claim.openedBy();
        if (action.equals("open")) {
            openedBy = by;
            claims.setOpenedBy(id, cid, by);
        }
        // A claim is numbered when it is settled (or approved); one already numbered keeps its number.
        if (settling && number == null) {
            number = numberFor(id, claim, claims, periods, settings);
            auditNumber = number;
            claims.setNumber(id, cid, number);
        }
        if (voidReason != null) claims.setVoidReason(id, cid, voidReason);
        // Settled one at a time (or rejected back to OPEN): no longer settled by a batch.
        if (action.equals("settle") || action.equals("reject")) claims.setBatch(id, cid, null);
        // A voided claim keeps its number (still never reused).
        if (action.equals("review"))
            audit.record("CLAIM_REVIEWED sheet=" + id + " by=" + by + " person=" + personName
                    + " amount=" + claim.amount() + " date=" + claim.date());
        audit.record(event + " sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + claim.amount() + " date=" + claim.date()
                + (auditNumber == null ? "" : " number=" + auditNumber)
                + (settling ? " due=" + (settledDue == null ? "n/a" : settledDue.toPlainString()) : "")
                + (action.equals("reject") ? " reason=" + why : "")
                + (reversing ? " reversed=" + (settledDue == null ? "n/a" : settledDue.setScale(2).toPlainString()) : "")
                + (voidReason != null ? " reason=" + voidReason : "")
                + (asOf != null && event.equals("CLAIM_SETTLED") ? " on=" + asOf.on() : ""));
        // A watched person's claim settled (or approved): one NOTIFY per watcher, before the rollup lines.
        if (settling) watches.notifyWatchers(id, by, claim.personId(), personName, auditNumber, audit);
        rollup.report(id, by, figuresBefore);
        claims.log(id, cid, to, by, claims.today(id), rollup.dueText(id, cid));
        ClaimResponse changed = claims.find(id, cid);
        return changed != null ? changed : new ClaimResponse(cid, claim.personId(), claim.amount(), claim.date(), claim.note(), to, number,
                settledDue == null ? null : settledDue.toPlainString(), openedBy, claim.stated(), claim.statedDue(),
                claim.corrects(), claim.dueBy());
    }

    /**
     * Re-settle a SETTLED claim (a steward only, never in a closed period): freeze it again at the figure
     * it would have today as an OPEN claim bound by no statement (today's rates, grades, floor and late
     * charge), logging a SETTLED line and auditing CLAIM_RESETTLED with the old and new figures.
     */
    private static ClaimResponse resettle(String id, String by, long cid, ClaimRepository claims,
            PeriodRepository periods, SettingRepository settings, Audit audit, Rollup rollup, WatchRepository watches)
            throws InvalidSheetException {
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        periods.requireOpen(id, ClaimRepository.dueByOf(claim));
        if (!claim.status().equals("SETTLED"))
            throw new InvalidSheetException("A " + claim.status() + " claim cannot be re-settled.");
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward can re-settle a claim.");
        String personName = claims.personName(id, claim.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        String old = rollup.dueText(id, cid);
        ClaimResponse asOpen = new ClaimResponse(claim.id(), claim.personId(), claim.amount(), claim.date(),
                claim.note(), "OPEN", claim.number(), null, claim.openedBy(), false, null, claim.corrects(),
                claim.dueBy()).withWaived(claim.waived()).withHeld(claim.held());
        BigDecimal figure = dueNow(id, asOpen, claims, settings, rollup);
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        if (!claims.changeStatus(id, cid, List.of("SETTLED"), "SETTLED"))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        claims.setSettledDue(id, cid, figure);
        audit.record("CLAIM_RESETTLED sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + claim.amount() + " date=" + claim.date()
                + (claim.number() == null ? "" : " number=" + claim.number())
                + " old=" + (old == null ? "n/a" : old)
                + " new=" + (figure == null ? "n/a" : figure.setScale(2).toPlainString()));
        watches.notifyWatchers(id, by, claim.personId(), personName, claim.number(), audit);
        rollup.report(id, by, figuresBefore);
        claims.log(id, cid, "SETTLED", by, claims.today(id), rollup.dueText(id, cid));
        ClaimResponse changed = claims.find(id, cid);
        return changed != null ? changed : claim;
    }

    /**
     * The number a claim settled now receives: with period numbering on (a from-date set and the sheet's
     * today on or after it) the next in its period's sequence (the period containing its due-by: <period>-<n>, or X-<n> in no period),
     * else the sheet's next number.
     */
    static String numberFor(String id, ClaimResponse claim, ClaimRepository claims, PeriodRepository periods,
            SettingRepository settings) {
        return ClaimNumbers.numberFor(id, claim, claims, periods, settings);
    }

    /**
     * An OPEN or PENDING claim's due now: as bound by the last statement (late charge included), else its
     * live figure at its date's rate held to at least the floor, plus its late charge on that floored figure;
     * null when it has no figure.
     */
    private static BigDecimal dueNow(String id, ClaimResponse claim, ClaimRepository claims,
            SettingRepository settings, Rollup rollup) {
        if (Rollup.bound(claim)) return Rollup.boundDue(claim);
        java.math.RoundingMode mode = rollup.rounding(id, claim);
        BigDecimal figure = Rollup.liveDue(claim.amount(),
                        claims.rateOf(id, claim.personId(), java.time.LocalDate.parse(claim.date()), claim.id()), mode);
        return Rollup.dueOn(claim, figure, Rollup.floorOf(claim, settings.floors(id)), rollup.late(id), mode);
    }
}
