package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Moves the claim to its new status, refusing a change its stored status does not allow. Opening a
 * claim records who opened it, who then (like the claim's last editor) may not settle or approve it; an
 * OPEN, PENDING or REVIEW claim has no number. Settling or approving a claim gives it the next number in
 * its sequence (a claim numbered before keeps its number) and fixes its due; voiding keeps a settled
 * claim's number (a number is never given again). A clerk
 * settling a claim whose due is above the clerk limit leaves it PENDING instead: a steward then approves
 * it (SETTLED, its due fixed then) or rejects it (back to OPEN, still bound by the last statement that
 * included it).
 */
public class ApplyStatusChange {
    public void apply(@Val ValidStatusChange request, @Val Claim claim, ClaimRepository repository,
            SettingRepository settings, net.officefloor.hq.app.voidreason.VoidReasonRepository voidReasons,
            net.officefloor.hq.app.person.StatementAsOf statementAsOf, net.officefloor.hq.app.person.PersonRepository people,
            Out<ClaimResponse> response,
            Out<Resettlement> resettlement) throws InvalidClaimException {
        ClaimStatus.Action action = request.action();
        refuse(request, claim, repository, settings);
        // Settled as of a date: the figure frozen is the claim's due as it stood at the end of that day.
        net.officefloor.hq.app.person.StatementAsOf.ClaimDue asOfDue = null;
        if (action == ClaimStatus.Action.SETTLE && request.on() != null) {
            var person = people.find(claim.sheetId(), claim.personId());
            asOfDue = person.isEmpty() ? null : statementAsOf.claimDue(person.get(), claim.id(), request.on());
            if (asOfDue == null) {
                throw new InvalidClaimException("This claim did not exist on " + request.on() + ": it cannot be settled as of then.");
            }
        }
        boolean steward = SettingRepository.STEWARD.equals(settings.roleOf(claim.sheetId(), request.user()));
        ClaimStatus to = action.to;
        if (action == ClaimStatus.Action.SETTLE && !steward) {
            // A clerk settles only a claim whose due is within the sheet's clerk limit (n/a is within any);
            // above it, the claim waits for a steward.
            // the clerk limit in force on the claim's own date
            BigDecimal limit = settings.clerkLimitOn(claim.sheetId(),
                    repository.gradeAt(claim, repository.today(claim.sheetId())), claim.date());
            BigDecimal due = asOfDue != null ? asOfDue.due() : repository.due(claim);
            if (limit != null && due != null && due.compareTo(limit) > 0) {
                to = ClaimStatus.PENDING;
            }
        }
        if (action == ClaimStatus.Action.OPEN && goesToReview(claim, repository, settings)) {
            to = ClaimStatus.REVIEW;
        }
        Claim changed = claim.withStatus(to, claim.number());
        if (action == ClaimStatus.Action.RESETTLE) {
            // Re-settling freezes the figure the claim would have today as an open claim bound by no
            // statement: today's rates, grades, floor and late charge.
            Claim live = new Claim(claim.id(), claim.sheetId(), claim.personId(), claim.amount(), claim.date(),
                    claim.note(), ClaimStatus.OPEN, claim.number(), null, claim.openedBy(), false, null,
                    claim.corrects(), claim.dueBy(), null, claim.proofs(), claim.splitFrom(), claim.lateEntry(), claim.ref(), claim.tags(), claim.held());
            changed = changed.withSettledDue(repository.due(live));
        } else if (to == ClaimStatus.SETTLED) {
            // Settling fixes the due it shows now (a stated claim's bound figure, pending or not,
            // else its due at the rate it has now); with no figure (n/a) it stays live.
            // The late charge is frozen in with it.
            changed = changed.withSettledDue(asOfDue != null ? asOfDue.due() : repository.due(claim));
        }
        if (!repository.updateStatus(changed, claim.status())) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        if (action == ClaimStatus.Action.OPEN) {
            // Opened (or held for a steward's review): who opened it is recorded; the number waits for settlement.
            changed = changed.withOpenedBy(request.user());
            repository.updateNumber(changed);
        } else if (to == ClaimStatus.SETTLED && changed.number() == null) {
            // Settled or approved: numbered now, the next number in its sequence by the date that places it
            // (taken only once the change went through, so a refused settle never takes a number).
            changed = changed.withStatus(to, repository.nextNumber(claim.sheetId(), claim.dueBy()));
            repository.updateNumber(changed);
        }
        if (action == ClaimStatus.Action.VOID && request.reason() != null) {
            voidReasons.recordVoid(claim.sheetId(), claim.id(), request.reason());
        }
        repository.log(changed, request.user());
        resettlement.set(new Resettlement(claim.settledDue(), changed.settledDue(),
                claim.status() == ClaimStatus.SETTLED));
        response.set(ClaimResponse.from(changed, repository));
    }

    /** Whether opening the claim sends it to REVIEW: its due is above the review threshold in force on its date. */
    /**
     * The sheet's maximum of open claims per person when the claim's person already has that many OPEN
     * or PENDING claims (other than the claim itself); null when the claim may be opened under it.
     */
    static Integer maxOpenReached(Claim claim, ClaimRepository repository, SettingRepository settings) {
        Integer max = settings.maxOpen(claim.sheetId());
        if (max == null) return null;
        return repository.openOrPendingOf(claim) >= max ? max : null;
    }

    static boolean goesToReview(Claim claim, ClaimRepository repository, SettingRepository settings) {
        BigDecimal threshold = settings.reviewThresholdOn(claim.sheetId(), claim.date());
        if (threshold == null) return false;
        BigDecimal due = repository.due(claim);
        return due != null && due.compareTo(threshold) > 0;
    }

    /**
     * Throws the refusal the change would be given, writing nothing: every rule checked before the claim is
     * moved (a bulk settle checks every claim this way before settling any).
     */
    static void refuse(ValidStatusChange request, Claim claim, ClaimRepository repository,
            SettingRepository settings) throws InvalidClaimException {
        ClaimStatus.Action action = request.action();
        if (!action.allowedFrom(claim.status())) {
            throw new InvalidClaimException(action.refusal + " This claim is "
                    + claim.status().name().toLowerCase() + ".");
        }
        if (action == ClaimStatus.Action.SETTLE && claim.deferredOn(repository.today(claim.sheetId()))) {
            throw new InvalidClaimException("This claim is deferred until " + claim.deferredUntil()
                    + ": it cannot be settled before then.");
        }
        java.util.List<ProofKind> missingKinds = new java.util.ArrayList<>();
        boolean settling = action == ClaimStatus.Action.SETTLE || action == ClaimStatus.Action.APPROVE;
        for (String k : settling ? settings.proofKinds(claim.sheetId()) : java.util.List.<String>of()) {
            ProofKind kind = ProofKind.parse(k);
            if (kind != null && repository.proofCount(claim.sheetId(), claim.id(), kind) == 0) missingKinds.add(kind);
        }
        if (settling && (claim.proofs() == 0 || !missingKinds.isEmpty())) {
            // A claim whose due is above the proof threshold in force on its date (its person's grade's
            // when one is set then, else the sheet's) needs a proof first, and while the sheet lists proof
            // kinds, one of each listed kind (n/a is within any threshold); refused before the clerk limit
            // is considered.
            BigDecimal threshold = settings.proofThresholdOn(claim.sheetId(), repository.gradeOn(claim), claim.date());
            BigDecimal due = repository.due(claim);
            if (threshold != null && due != null && due.compareTo(threshold) > 0) {
                String when = action == ClaimStatus.Action.SETTLE ? "settled." : "approved.";
                if (claim.proofs() == 0) {
                    throw new InvalidClaimException("This claim's due is above the proof threshold ("
                            + threshold.toPlainString() + "): add a proof before it is " + when);
                }
                throw new InvalidClaimException("This claim's due is above the proof threshold ("
                        + threshold.toPlainString() + "): add a proof of each kind it lacks ("
                        + missingKinds.stream().map(ProofKind::label).collect(java.util.stream.Collectors.joining(", "))
                        + ") before it is " + when);
            }
        }
        if (action == ClaimStatus.Action.OPEN && !repository.flagAllowsOpen(claim, request.user())) {
            throw new InvalidClaimException("This person is flagged ("
                    + repository.flagInForce(claim.sheetId(), claim.personId())
                    + "): only a steward may open their claims.");
        }
        if (action == ClaimStatus.Action.OPEN && !NoteRule.allowsOpen(claim, repository, settings)) {
            throw new InvalidClaimException("This claim's due is above the note threshold ("
                    + settings.noteThresholdOn(claim.sheetId(), claim.date()).toPlainString()
                    + "): add a note before it is opened.");
        }
        if (action == ClaimStatus.Action.OPEN) {
            // A period may cap the OPEN or PENDING claims each person has in it.
            Integer cap = repository.capReached(claim);
            if (cap != null) {
                throw new InvalidClaimException("This person already has " + cap + " open claim"
                        + (cap == 1 ? "" : "s") + " in this claim's period, its cap.");
            }
            // The sheet may cap the OPEN or PENDING claims each person has.
            Integer max = maxOpenReached(claim, repository, settings);
            if (max != null) {
                throw new InvalidClaimException("This person already has " + max + " open claim"
                        + (max == 1 ? "" : "s") + ", the sheet's maximum.");
            }
        }
        boolean steward = SettingRepository.STEWARD.equals(settings.roleOf(claim.sheetId(), request.user()));
        String perm = switch (action) {
            case OPEN -> "open";
            case SETTLE -> "settle";
            case VOID -> "void";
            default -> null;
        };
        if (perm != null && !settings.allows(claim.sheetId(), request.user(), perm)) {
            // The sheet's permission matrix decides which roles may open, settle or void.
            throw new InvalidClaimException(settings.refusal(claim.sheetId(), perm, perm + " a claim"));
        }
        if (action == ClaimStatus.Action.SETTLE && request.user().equals(claim.openedBy())) {
            // Four eyes: whoever opened a claim needs someone else to settle it.
            throw new InvalidClaimException("You opened this claim, so someone else must settle it.");
        }
        if (action == ClaimStatus.Action.SETTLE
                && request.user().equals(repository.editedBy(claim.sheetId(), claim.id()))) {
            // Four eyes: whoever last edited a claim needs someone else to settle it.
            throw new InvalidClaimException("You last edited this claim, so someone else must settle it.");
        }
        if (action == ClaimStatus.Action.VOID && claim.status() == ClaimStatus.SETTLED) {
            // A steward may void a settled claim within 7 days of its settlement (its status log's
            // SETTLED date) by the sheet's today; its frozen figure leaves every total.
            if (!steward) {
                throw new InvalidClaimException("Only a steward can void a settled claim.");
            }
            java.time.LocalDate settledOn = repository.settledOn(claim.sheetId(), claim.id());
            java.time.LocalDate today = repository.today(claim.sheetId());
            if (settledOn == null || today.isAfter(settledOn.plusDays(7))) {
                throw new InvalidClaimException("A settled claim can be voided only within 7 days of its settlement"
                        + (settledOn == null ? "." : " (" + settledOn + ")."));
            }
        }
        if (action == ClaimStatus.Action.RESTORE) {
            // A deleted draft can be restored only on the sheet's today it was deleted.
            java.time.LocalDate deletedOn = repository.loggedOn(claim.sheetId(), claim.id(), ClaimStatus.DELETED);
            java.time.LocalDate today = repository.today(claim.sheetId());
            if (deletedOn == null || !deletedOn.equals(today)) {
                throw new InvalidClaimException("A deleted claim can be restored only on the day it was deleted"
                        + (deletedOn == null ? "." : " (" + deletedOn + ")."));
            }
        }
        if (action == ClaimStatus.Action.REVIEW && !steward) {
            throw new InvalidClaimException("Only a steward can review a claim.");
        }
        if (action == ClaimStatus.Action.RESETTLE && !steward) {
            throw new InvalidClaimException("Only a steward can re-settle a settled claim.");
        }
        if (action == ClaimStatus.Action.APPROVE || action == ClaimStatus.Action.REJECT) {
            // The person's approver may approve or reject their pending claims as a steward may.
            if (!steward && !repository.isApprover(claim, request.user())) {
                throw new InvalidClaimException("Only a steward or the person's approver can " + action.name().toLowerCase()
                        + " a pending claim.");
            }
            if (action == ClaimStatus.Action.APPROVE && request.user().equals(claim.openedBy())) {
                throw new InvalidClaimException("You opened this claim, so another steward must approve it.");
            }
            if (action == ClaimStatus.Action.APPROVE
                    && request.user().equals(repository.editedBy(claim.sheetId(), claim.id()))) {
                throw new InvalidClaimException("You last edited this claim, so another steward must approve it.");
            }
        }
    }
}
