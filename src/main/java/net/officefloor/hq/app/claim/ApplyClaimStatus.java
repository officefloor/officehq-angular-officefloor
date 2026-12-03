package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.asof.AsOfView;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.Watchers;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyClaimStatus {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimStatusChange change, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
            Audit audit, Rollup rollup, PeriodRepository periods, SettingsRepository settings, AsOfView view,
            Out<ClaimResponse> claim) throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        claim.set(change(sheetId, claimId, change, sheets, claims, people, audit, rollup, periods, settings, false, view));
    }

    /** Make one status change to one claim, as the status endpoint does; answers the changed claim. */
    static ClaimResponse change(String sheetId, String claimId, ClaimStatusChange change, SheetRepository sheets,
            ClaimRepository claims, PersonRepository people, Audit audit, Rollup rollup, PeriodRepository periods,
            SettingsRepository settings) throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        return change(sheetId, claimId, change, sheets, claims, people, audit, rollup, periods, settings, false);
    }

    /**
     * Make one status change to one claim; when {@code judgedElsewhere}, the four-eyes rules and the proof rule
     * are not judged on this claim (a part-settle judges them on the claim it was split from).
     */
    static ClaimResponse change(String sheetId, String claimId, ClaimStatusChange change, SheetRepository sheets,
            ClaimRepository claims, PersonRepository people, Audit audit, Rollup rollup, PeriodRepository periods,
            SettingsRepository settings, boolean judgedElsewhere)
            throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        return change(sheetId, claimId, change, sheets, claims, people, audit, rollup, periods, settings,
                judgedElsewhere, null);
    }

    /**
     * Make one status change to one claim; a settle as of a date (with the as-of view to work it out) freezes the
     * claim's due as it stood at the end of that date.
     */
    static ClaimResponse change(String sheetId, String claimId, ClaimStatusChange change, SheetRepository sheets,
            ClaimRepository claims, PersonRepository people, Audit audit, Rollup rollup, PeriodRepository periods,
            SettingsRepository settings, boolean judgedElsewhere, AsOfView view)
            throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        String batchKey = change.batch();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        ClosedPeriods.refuse(periods, id, current);
        // a settle as of a date freezes the claim's due as it stood at the end of that date (as the as-of view
        // works it out); a date after the sheet's today, or a claim that did not exist then, is refused
        java.time.LocalDate settleOn = "CLAIM_SETTLED".equals(change.event()) ? change.on() : null;
        Then then = null;
        if (settleOn != null) {
            java.time.LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
            if (settleOn.isAfter(today)) {
                throw new InvalidClaimException("A claim cannot be settled as of " + settleOn
                        + ", after the sheet's today (" + today + ").");
            }
            if (view == null) {
                throw new InvalidClaimException("A claim cannot be settled as of a date here.");
            }
            long claim = cid;
            then = view.read(id, settleOn.toString(),
                    () -> claims.find(id, claim).isEmpty() ? null : new Then(claims.due(id, claim)));
            if (then == null) {
                throw new InvalidClaimException("The claim did not exist on " + settleOn + ": it cannot be settled as of then.");
            }
        }
        String action = switch (change.event()) {
            case "CLAIM_OPENED" -> "open";
            case "CLAIM_SETTLED" -> "settle";
            case "CLAIM_VOIDED" -> "void";
            default -> null;
        };
        if (action != null && !settings.allowed(id, action, change.user())) {
            throw new InvalidClaimException("Your role (" + settings.roleOf(id, change.user()) + ") may not "
                    + action + " a claim on this sheet.");
        }
        boolean steward = SettingsRepository.STEWARD.equals(settings.roleOf(id, change.user()));
        if ("CLAIM_OPENED".equals(change.event()) && !steward) {
            // while the person's flag is in force, only a steward may open a claim of theirs
            String flag = people.flagInForce(id, current.personId()).orElse(null);
            if (flag != null) {
                throw new InvalidClaimException("The person is flagged (" + flag + "): only a steward can open their claims.");
            }
        }
        boolean settle = "CLAIM_SETTLED".equals(change.event()) && "OPEN".equals(current.status());
        boolean approve = "CLAIM_APPROVED".equals(change.event()) && "PENDING".equals(current.status());
        if ((settle || approve) && !judgedElsewhere) {
            fourEyesAndProof(id, cid, current, change.user(), approve, claims, settings);
        }
        if (settle && current.deferred()) {
            throw new InvalidClaimException("A claim deferred until " + current.deferUntil()
                    + " cannot be settled before then.");
        }
        if ("CLAIM_OPENED".equals(change.event()) && (current.note() == null || current.note().isBlank())) {
            // a claim above the note threshold in force on its date cannot be opened with an empty note
            BigDecimal threshold = settings.noteThresholdOn(id, current.date()).orElse(null);
            BigDecimal due = threshold == null ? null : claims.due(id, cid);
            if (threshold != null && due != null && due.compareTo(threshold) > 0) {
                throw new InvalidClaimException("A claim whose due is above the note threshold of " + threshold
                        + " needs a note before it can be opened.");
            }
        }
        if ("CLAIM_OPENED".equals(change.event()) && "DRAFT".equals(current.status())) {
            // a claim whose due is above the review threshold in force on its date goes to REVIEW instead
            BigDecimal threshold = settings.reviewThresholdOn(id, current.date()).orElse(null);
            BigDecimal due = threshold == null ? null : claims.due(id, cid);
            if (threshold != null && due != null && due.compareTo(threshold) > 0) {
                change = new ClaimStatusChange(change.user(), "REVIEW", List.of("DRAFT"), "CLAIM_REVIEW");
            }
        }
        if ("CLAIM_REVIEWED".equals(change.event()) && !steward) {
            throw new InvalidClaimException("Only a steward can review a claim in REVIEW.");
        }
        if ("CLAIM_VOIDED".equals(change.event())) {
            // while the sheet has void reasons, a void needs one chosen from them; with none, no reason is kept
            List<String> reasons = settings.voidReasons(id);
            if (reasons.isEmpty()) {
                change = new ClaimStatusChange(change.user(), change.to(), change.from(), change.event());
            } else if (change.reason() == null) {
                throw new InvalidClaimException("Choose a reason for voiding the claim.");
            } else if (!reasons.contains(change.reason())) {
                throw new InvalidClaimException("The void reason " + change.reason() + " is not on the sheet's list.");
            }
        }
        if ("CLAIM_RESTORED".equals(change.event()) && "DELETED".equals(current.status())) {
            // a deleted claim may be restored only on the same sheet-today it was deleted
            java.time.LocalDate today = sheets.today(id).orElse(null);
            java.time.LocalDate deletedOn = lastOn(current, "DELETED");
            if (today == null || !today.equals(deletedOn)) {
                throw new InvalidClaimException("A DELETED claim can be restored only on the day it was deleted.");
            }
        }
        boolean voidSettled = "CLAIM_VOIDED".equals(change.event()) && "SETTLED".equals(current.status());
        if (voidSettled) {
            // a SETTLED claim may be voided only by a steward, within 7 days of its settlement by the sheet's today
            if (!steward) {
                throw new InvalidClaimException("Only a steward can void a SETTLED claim.");
            }
            java.time.LocalDate today = sheets.today(id).orElse(null);
            java.time.LocalDate settledOn = settledOn(current);
            if (today == null || settledOn == null || today.isBefore(settledOn)
                    || java.time.temporal.ChronoUnit.DAYS.between(settledOn, today) > 7) {
                throw new InvalidClaimException("A SETTLED claim can be voided only within 7 days of its settlement.");
            }
        }
        if (approve && !steward && !people.approverOf(id, current.personId()).filter(change.user()::equals).isPresent()) {
            throw new InvalidClaimException("Only a steward or the person's approver can approve a PENDING claim.");
        }
        if (settle && !steward) {
            // the clerk limit in force on the claim's own date (the grade's own, of the grade held then, else the sheet's)
            String grade = claims.gradeOn(id, current.personId(), java.time.LocalDate.parse(current.date()));
            BigDecimal limit = settings.clerkLimitOn(id, grade, current.date()).orElse(null);
            BigDecimal due = then != null ? then.due() : claims.due(id, cid);
            if (limit != null && due != null && due.compareTo(limit) > 0) {
                // above the clerk limit: the claim waits for a steward's approval
                change = new ClaimStatusChange(change.user(), "PENDING", List.of("OPEN"), "CLAIM_PENDING");
            }
        }
        boolean opening = "CLAIM_OPENED".equals(change.event()) || "CLAIM_REVIEWED".equals(change.event());
        if (opening && current.dueBy() != null) {
            // a period may cap each person's OPEN or PENDING claims in it (those whose due-by falls in it)
            var period = periods.lockContaining(id, java.time.LocalDate.parse(current.dueBy())).orElse(null);
            if (period != null && period.cap() != null && claims.openOrPendingBetween(id, current.personId(),
                    java.time.LocalDate.parse(period.from()), java.time.LocalDate.parse(period.to())) >= period.cap()) {
                throw new InvalidClaimException("The person already has " + period.cap()
                        + " open or pending claims in period " + period.name() + ".");
            }
        }
        if ((opening || "CLAIM_REVIEW".equals(change.event())) && !"OPEN".equals(current.status())
                && !"PENDING".equals(current.status())) {
            // the sheet may cap how many OPEN or PENDING claims each person has at once
            Integer max = settings.maxOpen(id).orElse(null);
            if (max != null && claims.openOrPending(id, current.personId()) >= max) {
                throw new InvalidClaimException("The person already has " + max + " open or pending claims.");
            }
        }
        Rollup.Snapshot before = rollup.take(id);
        if (!claims.changeStatus(id, cid, change.from(), change.to())) {
            String now = claims.find(id, cid).map(ClaimResponse::status).orElse(current.status());
            throw new InvalidClaimException("A " + now + " claim cannot be made " + change.to() + ".");
        }
        // the claim row is now locked by this transaction, so its number can be read and changed safely
        String number = claims.find(id, cid).map(ClaimResponse::number).orElse(null);
        if (opening) {
            // its number waits until it is settled or approved
            if ("CLAIM_OPENED".equals(change.event())) {
                claims.setOpenedBy(id, cid, change.user());
            }
        } else if ("CLAIM_REVIEW".equals(change.event())) {
            // held for a steward's review: who opened it is recorded, its number waits until it is reviewed
            claims.setOpenedBy(id, cid, change.user());
        } else if ("SETTLED".equals(change.to())) {
            if (number == null && !"SETTLED".equals(current.status()) && current.dueBy() != null) {
                // settled or approved: given the next number of its sequence, by the date that places it now
                number = ClaimNumbering.assignNext(id, cid, current.dueBy(), sheets, claims, periods, settings);
            }
            // frozen at the figure its last statement bound it to, else its live figure (an approved PENDING claim too)
            claims.freezeDue(id, cid);
            if (then != null && "CLAIM_SETTLED".equals(change.event())) {
                // settled as of a date: frozen at its due as it stood at the end of that date
                claims.setSettledDue(id, cid, then.due());
            }
        }
        if (settle) {
            // settled (or sent to PENDING) by a bulk settle: it joins that batch; one at a time: in none
            claims.setBatch(id, cid, batchKey);
        }
        if ("CLAIM_VOIDED".equals(change.event())) {
            claims.setVoidReason(id, cid, change.reason());
        }
        claims.log(id, cid, change.user());
        ClaimResponse changed = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        String name = people.name(id, changed.personId()).orElse("");
        List<String> fields = new ArrayList<>(
                List.of("person=" + name, "amount=" + changed.amount(), "date=" + changed.date()));
        if ("CLAIM_REVIEWED".equals(change.event())) {
            // reviewed, then opened with its number, by the steward
            audit.change(change.event(), id, change.user(), fields.toArray(String[]::new));
            change = new ClaimStatusChange(change.user(), "OPEN", List.of("REVIEW"), "CLAIM_OPENED");
        }
        if (number != null) {
            fields.add("number=" + number);
        }
        if ("SETTLED".equals(changed.status())) {
            fields.add("due=" + (changed.settledDue() == null ? "n/a" : changed.settledDue()));
        }
        if (then != null && "SETTLED".equals(changed.status()) && "CLAIM_SETTLED".equals(change.event())) {
            fields.add("on=" + settleOn);
        }
        if (voidSettled) {
            fields.add("reversed=" + (changed.settledDue() == null ? "n/a" : changed.settledDue()));
        }
        if (change.reason() != null) {
            fields.add("reason=" + change.reason());
        }
        audit.change(change.event(), id, change.user(), fields.toArray(String[]::new));
        if ("SETTLED".equals(changed.status())) {
            Watchers.notify(people, audit, id, change.user(), changed.personId(), name, number);
        }
        rollup.record(id, change.user(), before);
        return changed;
    }

    /**
     * The four-eyes rules (the user who opened or last edited the claim may not settle or approve it) and the
     * proof rule (a claim whose due is above the proof threshold in force on its date needs its proofs).
     */
    static void fourEyesAndProof(String id, long cid, ClaimResponse current, String user, boolean approve,
            ClaimRepository claims, SettingsRepository settings) throws InvalidClaimException {
        if (user.equals(current.openedBy())) {
            throw new InvalidClaimException("The user who opened a claim cannot "
                    + (approve ? "approve" : "settle") + " it.");
        }
        if (claims.editedBy(id, cid).filter(user::equals).isPresent()) {
            throw new InvalidClaimException("The user who last edited a claim cannot "
                    + (approve ? "approve" : "settle") + " it.");
        }
        // a claim above the proof threshold in force on its date needs a proof, before any clerk limit
        String grade = claims.gradeOn(id, current.personId(), java.time.LocalDate.parse(current.date()));
        BigDecimal threshold = settings.proofThresholdOn(id, grade, current.date()).orElse(null);
        BigDecimal due = threshold == null ? null : claims.due(id, cid);
        if (threshold != null && due != null && due.compareTo(threshold) > 0 && current.proofs() == 0) {
            throw new InvalidClaimException("A claim whose due is above the proof threshold of " + threshold
                    + " needs a proof before it can be " + (approve ? "approved" : "settled") + ".");
        }
        if (threshold != null && due != null && due.compareTo(threshold) > 0) {
            // while the sheet lists proof kinds, it needs a proof of each one
            int photos = current.photoProofs();
            int receipts = current.proofs() - photos;
            for (String kind : settings.proofKinds(id)) {
                int count = "photo".equals(kind) ? photos : receipts;
                if (count == 0) {
                    throw new InvalidClaimException("A claim whose due is above the proof threshold of " + threshold
                            + " needs a " + kind + " proof before it can be " + (approve ? "approved" : "settled") + ".");
                }
            }
        }
    }

    /** A claim as it stood at the end of a settle's as-of date: its due then (null when n/a). */
    private record Then(BigDecimal due) {
    }

    /** The date a SETTLED claim was settled: that of the last SETTLED line of its status log; null when none. */
    private static java.time.LocalDate settledOn(ClaimResponse c) {
        return lastOn(c, "SETTLED");
    }

    /** The date of the last line of a claim's status log with the status; null when none. */
    private static java.time.LocalDate lastOn(ClaimResponse c, String status) {
        java.time.LocalDate on = null;
        for (String line : c.log() == null ? List.<String>of() : c.log()) {
            if (line.startsWith(status + " by ")) {
                int at = line.lastIndexOf(" on ");
                if (at >= 0 && line.length() >= at + 14) {
                    on = java.time.LocalDate.parse(line.substring(at + 4, at + 14));
                }
            }
        }
        return on;
    }
}
