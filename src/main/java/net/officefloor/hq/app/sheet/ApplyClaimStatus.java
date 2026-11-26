package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Applies the validated action to a claim of the sheet when its current status allows it, and publishes the sheet. */
public class ApplyClaimStatus {
    /** How many days after its settlement (by the sheet's today) a steward may still void a SETTLED claim. */
    static final int VOID_SETTLED_DAYS = 7;

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimAction action, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, SheetHistory history, Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimStatusException,
            ClosedPeriodException, java.sql.SQLException {
        String id = SheetIds.valid(sheetId);
        long cid = Ids.parse(claimId);
        if (action.kind() == ClaimAction.Kind.SETTLE && action.on() != null) {
            action = asOf(id, cid, action, repository, history);
        }
        sheet.set(change(id, cid, action, user, audit, repository));
    }

    /** Works out the due a claim settled as of a date freezes at: its due as the as-of view shows it at the end of
     *  that date. Refuses a date after the sheet's today, and a claim that did not exist then. Writes nothing. */
    private static ClaimAction asOf(String id, long cid, ClaimAction action, SheetRepository repository,
            SheetHistory history) throws ClaimNotFoundException, InvalidClaimStatusException, java.sql.SQLException {
        if (cid < 0 || repository.claimStatus(id, cid) == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        LocalDate today = repository.today(id);
        if (today != null && action.on().isAfter(today)) {
            throw new InvalidClaimStatusException("A claim cannot be settled as of a date after the sheet's today", true);
        }
        Sheet then = history.findAsOf(id, action.on());
        String due = null;
        boolean found = false;
        for (Person p : then.people()) {
            for (Claim c : p.claims()) {
                if (c.id() == cid) {
                    found = true;
                    due = c.due();
                }
            }
        }
        if (!found) {
            throw new InvalidClaimStatusException("The claim did not exist on " + action.on(), true);
        }
        return new ClaimAction(action.kind(), action.reason(), action.on(),
                due == null || due.isBlank() ? SheetRepository.NA : due);
    }

    /** Refuses opening a claim when the period its due-by lies in caps its person's OPEN or PENDING claims and the
     *  person already has that many in it. */
    static void checkPeriodCap(SheetRepository repository, String id, long cid) throws InvalidClaimStatusException {
        java.time.LocalDate dueBy = repository.claim(id, cid).dueBy();
        if (dueBy == null) {
            return;
        }
        for (SheetRepository.StoredPeriod p : repository.periods(id)) {
            if (p.cap() != null && p.contains(dueBy)
                    && repository.liveClaimsInRange(id, cid, p.from(), p.to()) >= p.cap()) {
                throw new InvalidClaimStatusException("This person already has " + p.cap()
                        + " open or pending claims in period " + p.name(), true);
            }
        }
    }

    /** Refuses opening a claim when the sheet's maximum of open claims is set and the claim's person already has
     *  that many OPEN or PENDING claims. */
    static void checkMaxOpen(SheetRepository repository, String id, long cid) throws InvalidClaimStatusException {
        Integer max = repository.maxOpen(id);
        if (max != null && repository.liveClaimsOfPerson(id, cid) >= max) {
            throw new InvalidClaimStatusException("This person already has " + max + " open or pending claims", true);
        }
    }

    /** Applies one action to a claim of the sheet, writing its audit records; returns the sheet after the change.
     *  A refused change throws and writes nothing. */
    static Sheet change(String id, long cid, ClaimAction action, String user, SheetAudit audit,
            SheetRepository repository) throws ClaimNotFoundException, InvalidClaimStatusException,
            ClosedPeriodException {
        return change(id, cid, action, user, audit, repository, false);
    }

    /** As {@link #change}; with {@code judged} the four-eyes and proof rules of a settle were already judged on
     *  another claim (the original a part-settle split this claim off) and are not judged again here. */
    static Sheet change(String id, long cid, ClaimAction action, String user, SheetAudit audit,
            SheetRepository repository, boolean judged) throws ClaimNotFoundException, InvalidClaimStatusException,
            ClosedPeriodException {
        Sheet before = repository.find(id);
        ClaimStatus current = cid < 0 ? null : repository.claimStatus(id, cid);
        if (current == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        repository.checkOpenPeriod(id, repository.claim(id, cid).dueBy());
        String by = user == null ? "" : user.trim();
        boolean steward = "steward".equals(repository.role(id, by));
        String perm = switch (action.kind()) {
            case OPEN -> "open";
            case SETTLE -> "settle";
            case VOID -> "void";
            default -> null;
        };
        if (perm != null && !repository.allowed(id, perm, by)) {
            throw new InvalidClaimStatusException("Your role may not " + perm + " a claim", true);
        }
        if (action.kind() == ClaimAction.Kind.RESETTLE) {
            return resettle(id, cid, current, steward, by, user, audit, repository, before);
        }
        if (action.kind() == ClaimAction.Kind.REVIEW) {
            return review(id, cid, current, steward, by, user, audit, repository, before);
        }
        ClaimStatus target;
        Set<ClaimStatus> from;
        String reversed = null; // the frozen figure a voided SETTLED claim takes out of the totals
        switch (action.kind()) {
            case OPEN -> {
                target = ClaimStatus.OPEN;
                from = Set.of(ClaimStatus.DRAFT);
                if (current == ClaimStatus.DRAFT) {
                    if (!steward && repository.claimPersonFlagged(id, cid)) {
                        throw new InvalidClaimStatusException(
                                "This person is flagged: only a steward may open their claims", true);
                    }
                    checkNote(repository, id, cid);
                    checkPeriodCap(repository, id, cid);
                    checkMaxOpen(repository, id, cid);
                    if (aboveReviewThreshold(repository, id, cid)) {
                        target = ClaimStatus.REVIEW; // waits for a steward's review, unnumbered
                    }
                }
            }
            case SETTLE -> {
                target = ClaimStatus.SETTLED;
                from = Set.of(ClaimStatus.OPEN);
                if (current == ClaimStatus.OPEN) {
                    if (!judged) {
                        checkSettleOpen(repository, id, cid, by);
                    }
                    BigDecimal limit = repository.clerkLimitFor(id, cid);
                    if (limit != null && !steward) {
                        String due = action.onDue() != null ? action.onDue() : settleDue(repository, id, cid);
                        if (!SheetRepository.NA.equals(due) && new BigDecimal(due).compareTo(limit) > 0) {
                            target = ClaimStatus.PENDING; // above the clerk limit: waits for a steward
                        }
                    }
                }
            }
            case APPROVE -> {
                target = ClaimStatus.SETTLED;
                from = Set.of(ClaimStatus.PENDING);
                if (current == ClaimStatus.PENDING) {
                    if (!steward && !repository.claimApprover(id, cid, by)) {
                        throw new InvalidClaimStatusException("Only a steward or the person's approver can approve a claim", true);
                    }
                    String openedBy = repository.claim(id, cid).openedBy();
                    if (openedBy != null && openedBy.equals(by)) {
                        throw new InvalidClaimStatusException("The user who opened a claim cannot approve it", true);
                    }
                    String editedBy = repository.claimEditedBy(id, cid);
                    if (editedBy != null && editedBy.equals(by)) {
                        throw new InvalidClaimStatusException("The user who last edited a claim cannot approve it", true);
                    }
                    checkProofs(repository, id, cid, "approved");
                }
            }
            case DELETE -> {
                target = ClaimStatus.DELETED;
                from = Set.of(ClaimStatus.DRAFT);
            }
            case RESTORE -> {
                target = ClaimStatus.DRAFT;
                from = Set.of(ClaimStatus.DELETED);
                if (current == ClaimStatus.DELETED) {
                    LocalDate deletedOn = repository.loggedOn(id, cid, ClaimStatus.DELETED);
                    LocalDate today = repository.today(id);
                    if (deletedOn == null || today == null || !deletedOn.equals(today)) {
                        throw new InvalidClaimStatusException(
                                "A DELETED claim can only be restored on the day it was deleted", true);
                    }
                }
            }
            case REJECT -> {
                target = ClaimStatus.OPEN;
                from = Set.of(ClaimStatus.PENDING);
                if (current == ClaimStatus.PENDING && !steward && !repository.claimApprover(id, cid, by)) {
                    throw new InvalidClaimStatusException("Only a steward or the person's approver can reject a claim", true);
                }
            }
            default -> {
                target = ClaimStatus.VOID;
                from = Set.of(ClaimStatus.DRAFT, ClaimStatus.OPEN, ClaimStatus.PENDING, ClaimStatus.REVIEW);
                if (current == ClaimStatus.SETTLED) {
                    // a steward may void a SETTLED claim within 7 days of its settlement by the sheet's today
                    if (!steward) {
                        throw new InvalidClaimStatusException("Only a steward can void a SETTLED claim", true);
                    }
                    java.time.LocalDate settledOn = repository.settledOn(id, cid);
                    java.time.LocalDate today = repository.today(id);
                    if (settledOn == null || today == null || today.isBefore(settledOn)
                            || today.isAfter(settledOn.plusDays(VOID_SETTLED_DAYS))) {
                        throw new InvalidClaimStatusException("A SETTLED claim can only be voided within "
                                + VOID_SETTLED_DAYS + " days of its settlement", true);
                    }
                    String frozen = repository.currentDue(id, cid);
                    reversed = frozen == null ? SheetRepository.NA : frozen;
                    from = Set.of(ClaimStatus.SETTLED);
                }
            }
        }
        String voidReason = null; // the reason from the sheet's list a void is made with
        if (action.kind() == ClaimAction.Kind.VOID) {
            java.util.List<String> reasons = repository.voidReasons(id);
            if (!reasons.isEmpty()) {
                if (action.reason() == null) {
                    throw new InvalidClaimStatusException("Choose a void reason to void the claim", true);
                }
                if (!reasons.contains(action.reason())) {
                    throw new InvalidClaimStatusException(action.reason() + " is not a void reason", true);
                }
                voidReason = action.reason();
            }
        }
        String settling = target != ClaimStatus.SETTLED ? null
                : action.onDue() != null ? action.onDue() : settleDue(repository, id, cid);
        if (!repository.moveClaim(id, cid, target, from)) {
            throw new InvalidClaimStatusException(refusal(current, action.kind()), true);
        }
        StoredClaim claim = repository.claim(id, cid);
        String number = claim.number();
        String due = null;
        if (target == ClaimStatus.SETTLED) {
            due = settling;
            repository.setSettledDue(id, cid, SheetRepository.NA.equals(due) ? null : new BigDecimal(due));
            if (number == null) {
                number = repository.numberClaim(id, cid); // a claim takes its number when it is settled or approved
            }
        }
        if (action.kind() == ClaimAction.Kind.OPEN) {
            repository.setOpenedBy(id, cid, by);
        } // a voided claim keeps its number (if it had one); the number is never given again
        if (action.kind() == ClaimAction.Kind.REJECT) {
            repository.setRejectReason(id, cid, action.reason());
        }
        if (voidReason != null) {
            repository.setVoidReason(id, cid, voidReason);
        }
        repository.logClaimStatus(id, cid, by);
        String event = switch (action.kind()) {
            case OPEN -> target == ClaimStatus.REVIEW ? "CLAIM_REVIEW" : "CLAIM_OPENED";
            case REVIEW -> "CLAIM_REVIEWED";
            case SETTLE -> target == ClaimStatus.PENDING ? "CLAIM_PENDING" : "CLAIM_SETTLED";
            case APPROVE -> "CLAIM_APPROVED";
            case REJECT -> "CLAIM_REJECTED";
            case VOID -> "CLAIM_VOIDED";
            case RESETTLE -> "CLAIM_RESETTLED";
            case DELETE -> "CLAIM_DELETED";
            case RESTORE -> "CLAIM_RESTORED";
        };
        String extra = due != null ? " due=" + due
                : action.kind() == ClaimAction.Kind.REJECT ? " reason=" + action.reason()
                : reversed != null ? " reversed=" + reversed : "";
        if (voidReason != null) {
            extra += " reason=" + voidReason;
        }
        if (action.on() != null && target == ClaimStatus.SETTLED) {
            extra += " on=" + action.on();
        }
        audit.claimEvent(id, user, event, claim.person(), claim.amount(), claim.date(), number, extra);
        if (target == ClaimStatus.SETTLED) {
            notifyWatchers(id, cid, user, claim.person(), number, audit, repository);
        }
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        return after;
    }

    /** Refuses (throws) when the user could not settle the claim of the sheet now, by exactly the rules of settling
     *  it on its own; writes nothing. Going to PENDING is not a refusal. */
    static void checkSettle(String id, long cid, String user, SheetRepository repository)
            throws ClaimNotFoundException, InvalidClaimStatusException, ClosedPeriodException {
        ClaimStatus current = cid < 0 ? null : repository.claimStatus(id, cid);
        if (current == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        repository.checkOpenPeriod(id, repository.claim(id, cid).dueBy());
        String by = user == null ? "" : user.trim();
        if (!repository.allowed(id, "settle", by)) {
            throw new InvalidClaimStatusException("Your role may not settle a claim", true);
        }
        if (current != ClaimStatus.OPEN) {
            throw new InvalidClaimStatusException(refusal(current, ClaimAction.Kind.SETTLE), true);
        }
        checkSettleOpen(repository, id, cid, by);
    }

    /** The refusals particular to settling an OPEN claim. */
    private static void checkSettleOpen(SheetRepository repository, String id, long cid, String by)
            throws InvalidClaimStatusException {
        if (repository.isDeferred(id, cid)) {
            throw new InvalidClaimStatusException("A deferred claim cannot be settled until its date", true);
        }
        String openedBy = repository.claim(id, cid).openedBy();
        if (openedBy != null && openedBy.equals(by)) {
            throw new InvalidClaimStatusException("The user who opened a claim cannot settle it", true);
        }
        String editedBy = repository.claimEditedBy(id, cid);
        if (editedBy != null && editedBy.equals(by)) {
            throw new InvalidClaimStatusException("The user who last edited a claim cannot settle it", true);
        }
        checkProofs(repository, id, cid, "settled");
    }

    /** Re-settles a SETTLED claim (a steward only): freezes it again at the figure it would show today as an open
     *  claim bound by no statement, logs a SETTLED line and writes CLAIM_RESETTLED with the old and new figures. */
    private static Sheet resettle(String id, long cid, ClaimStatus current, boolean steward, String by, String user,
            SheetAudit audit, SheetRepository repository, Sheet before) throws InvalidClaimStatusException {
        if (!steward) {
            throw new InvalidClaimStatusException("Only a steward can re-settle a claim", true);
        }
        if (current != ClaimStatus.SETTLED) {
            throw new InvalidClaimStatusException("A " + current + " claim cannot be re-settled", true);
        }
        String old = repository.currentDue(id, cid);
        String figure = repository.openDue(id, cid);
        repository.setSettledDue(id, cid, SheetRepository.NA.equals(figure) ? null : new BigDecimal(figure));
        repository.logClaimStatus(id, cid, by);
        StoredClaim claim = repository.claim(id, cid);
        audit.claimEvent(id, user, "CLAIM_RESETTLED", claim.person(), claim.amount(), claim.date(), claim.number(),
                " old=" + (old == null ? SheetRepository.NA : old) + " new=" + figure);
        notifyWatchers(id, cid, user, claim.person(), claim.number(), audit, repository);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        return after;
    }

    /** Reviews a REVIEW claim (a steward only): it becomes OPEN, still unnumbered; writes CLAIM_REVIEWED then
     *  CLAIM_OPENED. Who opened it stays recorded as it was. */
    private static Sheet review(String id, long cid, ClaimStatus current, boolean steward, String by, String user,
            SheetAudit audit, SheetRepository repository, Sheet before) throws InvalidClaimStatusException {
        if (current != ClaimStatus.REVIEW) {
            throw new InvalidClaimStatusException(refusal(current, ClaimAction.Kind.REVIEW), true);
        }
        if (!steward) {
            throw new InvalidClaimStatusException("Only a steward can review a claim", true);
        }
        checkPeriodCap(repository, id, cid);
        checkMaxOpen(repository, id, cid);
        if (!repository.moveClaim(id, cid, ClaimStatus.OPEN, Set.of(ClaimStatus.REVIEW))) {
            throw new InvalidClaimStatusException(refusal(current, ClaimAction.Kind.REVIEW), true);
        }
        repository.logClaimStatus(id, cid, by);
        StoredClaim claim = repository.claim(id, cid);
        audit.claimEvent(id, user, "CLAIM_REVIEWED", claim.person(), claim.amount(), claim.date(), null, "");
        audit.claimEvent(id, user, "CLAIM_OPENED", claim.person(), claim.amount(), claim.date(), claim.number(), "");
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        return after;
    }

    /** Whether the claim's due is above the review threshold in force on its date (none: never). */
    private static boolean aboveReviewThreshold(SheetRepository repository, String id, long cid) {
        BigDecimal threshold = repository.settings(id).reviewThreshold(repository.claim(id, cid).date());
        if (threshold == null) {
            return false;
        }
        String due = settleDue(repository, id, cid);
        return !SheetRepository.NA.equals(due) && new BigDecimal(due).compareTo(threshold) > 0;
    }

    /** One NOTIFY line per user watching the claim's person, in the order they started watching. */
    private static void notifyWatchers(String id, long cid, String user, String person, String number,
            SheetAudit audit, SheetRepository repository) {
        for (String watcher : repository.claimWatchers(id, cid)) {
            audit.notify(id, user, watcher, person, number);
        }
    }

    /** Refuses settling or approving a claim with no proofs (or, while the sheet's proof kinds are set, without a
     *  proof of each listed kind) whose due is above the proof threshold in force on its
     *  date: its person's grade's (on that date) when set, else the sheet's (none: no threshold). */
    private static void checkProofs(SheetRepository repository, String id, long cid, String verb)
            throws InvalidClaimStatusException {
        LocalDate date = repository.claim(id, cid).date();
        Long personId = repository.claimPersonId(id, cid);
        String grade = personId == null ? null : repository.grades(id).on(personId, date);
        BigDecimal threshold = repository.settings(id).proofThresholdFor(grade, date);
        if (threshold == null) {
            return;
        }
        java.util.List<String> kinds = ProofKinds.parse(repository.proofKinds(id));
        java.util.Map<String, Integer> byKind = repository.proofsByKind(id, cid);
        String missing = kinds.stream().filter(k -> byKind.getOrDefault(k, 0) == 0).findFirst().orElse(null);
        if (repository.proofs(id, cid) > 0 && missing == null) {
            return;
        }
        String due = settleDue(repository, id, cid);
        if (!SheetRepository.NA.equals(due) && new BigDecimal(due).compareTo(threshold) > 0) {
            throw new InvalidClaimStatusException("A claim with a due above the proof threshold of " + threshold
                    + " cannot be " + verb + " without " + (missing == null ? "a proof" : "a proof of kind " + missing), true);
        }
    }

    /** Refuses opening a claim with an empty note whose due is above the note threshold in force on its date
     *  (none: no threshold). */
    private static void checkNote(SheetRepository repository, String id, long cid)
            throws InvalidClaimStatusException {
        BigDecimal threshold = repository.settings(id).noteThreshold(repository.claim(id, cid).date());
        String note = repository.claimNote(id, cid);
        if (threshold == null || (note != null && !note.isBlank())) {
            return;
        }
        String due = settleDue(repository, id, cid);
        if (!SheetRepository.NA.equals(due) && new BigDecimal(due).compareTo(threshold) > 0) {
            throw new InvalidClaimStatusException("A claim with a due above the note threshold of " + threshold
                    + " cannot be opened with an empty note", true);
        }
    }

    /** The due a claim of the sheet settles at: the due it shows now — its figure (bound by a statement when
     *  stated, else live) plus any late charge — or n/a. Read before the claim moves. */
    private static String settleDue(SheetRepository repository, String id, long cid) {
        String due = repository.currentDue(id, cid);
        if (due != null && !SheetRepository.NA.equals(due)) {
            return due;
        }
        // shown n/a (bound to n/a or no rate): settles at its live due, as before
        return SheetRepository.due(repository.claim(id, cid).amount(), repository.claimRate(id, cid),
                repository.settings(id).floor(repository.claim(id, cid).date()), repository.claimRounding(id, cid));
    }

    private static String refusal(ClaimStatus current, ClaimAction.Kind kind) {
        String verb = switch (kind) {
            case OPEN -> "opened";
            case SETTLE -> "settled";
            case APPROVE -> "approved";
            case REJECT -> "rejected";
            case VOID -> "voided";
            case RESETTLE -> "re-settled";
            case DELETE -> "deleted";
            case RESTORE -> "restored";
            case REVIEW -> "reviewed";
        };
        return "A " + current + " claim cannot be " + verb;
    }
}
