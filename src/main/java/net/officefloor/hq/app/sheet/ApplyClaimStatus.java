package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Change a claim's status: open (DRAFT to OPEN), settle (OPEN to SETTLED), void (DRAFT, OPEN or PENDING to
 * VOID), approve (PENDING to SETTLED), reject with a reason (PENDING back to OPEN) or resettle (a steward freezes
 * a SETTLED claim again at its figure today). A change the claim's
 * status does not allow is refused and nothing changes. The user who opened a claim may not settle or approve
 * it (four eyes), and neither may the user who last edited it. A clerk (any user not set as a steward) who settles a claim whose due is above the sheet's
 * clerk limit, when there is one, sends it to PENDING instead; a claim with no due is within any limit. Only a
 * steward, or the user set as the person's approver, may approve or reject a PENDING claim. A claim whose due is above the proof threshold in force on its
 * date cannot be settled or approved while its proofs count is 0, nor, while the sheet's proof kinds are set, without a proof of each listed kind (checked before the clerk limit). A DRAFT claim whose due is above the note
 * threshold in force on its date cannot be opened while its note is empty. Open, settle and
 * void are refused for a user whose role the permission matrix does not allow them (approve and reject stay with
 * stewards). A steward may void a SETTLED claim within 7 days of its settlement (the status log's last SETTLED
 * date) by the sheet's today; its frozen figure leaves every total and CLAIM_VOIDED ends with reversed=<figure>.
 * While the sheet's list of void reasons is not empty, a void needs a reason from it (refused otherwise); the
 * claim keeps it and CLAIM_VOIDED ends with reason=<reason>. Delete moves a DRAFT claim to DELETED (it counts
 * nowhere and cannot be edited, opened or voided; CLAIM_DELETED); restore moves a DELETED claim back to DRAFT
 * (CLAIM_RESTORED), only on the same sheet-today it was deleted. A DRAFT claim whose due is above the review
 * threshold in force on its date goes to REVIEW when opened instead of OPEN (CLAIM_REVIEW, no number yet; who opened
 * it is kept); a steward's review makes it OPEN (CLAIM_REVIEWED, then CLAIM_OPENED), anyone else is
 * refused. A REVIEW claim counts nowhere and can only be reviewed or voided. A claim takes its number when it is
 * settled or approved (the next in its sequence by its date then); an OPEN, PENDING or REVIEW claim has none.
 */
public class ApplyClaimStatus {

    private record Transition(Set<String> from, String to, String event, String permission) {
    }

    private static final Map<String, Transition> ACTIONS = Map.of(
            "delete", new Transition(Set.of("DRAFT"), "DELETED", "CLAIM_DELETED", null),
            "restore", new Transition(Set.of("DELETED"), "DRAFT", "CLAIM_RESTORED", null),
            "open", new Transition(Set.of("DRAFT"), "OPEN", "CLAIM_OPENED", "open"),
            "settle", new Transition(Set.of("OPEN"), "SETTLED", "CLAIM_SETTLED", "settle"),
            "void", new Transition(Set.of("DRAFT", "OPEN", "PENDING", "SETTLED", "REVIEW"), "VOID", "CLAIM_VOIDED", "void"),
            "review", new Transition(Set.of("REVIEW"), "OPEN", "CLAIM_OPENED", null),
            "approve", new Transition(Set.of("PENDING"), "SETTLED", "CLAIM_APPROVED", null),
            "reject", new Transition(Set.of("PENDING"), "OPEN", "CLAIM_REJECTED", null));

    /** How many days after its settlement a steward may still void a SETTLED claim. */
    private static final int VOID_SETTLED_DAYS = 7;

    /** A DRAFT claim opened whose due is above the review threshold in force on its date waits for a review. */
    private static final Transition REVIEW = new Transition(Set.of("DRAFT"), "REVIEW", "CLAIM_REVIEW", "open");

    private static final Transition PENDING = new Transition(Set.of("OPEN"), "PENDING", "CLAIM_PENDING", null);

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimStatusRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        String action = request == null || request.action() == null ? "" : request.action().trim();
        Transition t = ACTIONS.get(action);
        if (t == null && !"resettle".equals(action)) {
            throw new InvalidSheetException("The action must be open, settle, void, approve, reject, resettle, delete, restore or review.");
        }
        store.ensure(id);
        Rollup figures = Rollup.of(id, store);
        if (t == null) {
            resettle(id, cid, user, store, audit);
            sheet.set(Rollup.record(figures, id, user, store, audit));
            return;
        }
        String reason = request.reason() == null ? "" : request.reason().strip();
        java.time.LocalDate on = null;
        String onText = request.on() == null ? "" : request.on().strip();
        if ("settle".equals(action) && !onText.isEmpty()) {
            try {
                on = java.time.LocalDate.parse(onText);
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidSheetException("The settle date must be a date (yyyy-mm-dd).");
            }
        }
        change(id, cid, t, reason, user, store, audit, false, false, on);
        if ("settle".equals(action)) {
            store.setClaimSettleBatch(id, cid, null); // settled one at a time: no batch
        }
        sheet.set(Rollup.record(figures, id, user, store, audit));
    }

    /** Open one claim of the sheet as {@code user}: refused (nothing written) as a single open would be. */
    static void open(String id, long cid, String user, SheetStore store, Audit audit) throws InvalidSheetException {
        change(id, cid, ACTIONS.get("open"), "", user, store, audit, false, false);
    }

    /**
     * Void one claim of the sheet as {@code user} with {@code reason} (blank for none), by exactly the rules of a
     * single void: refused (nothing written) as a single void would be.
     */
    static void voidClaim(String id, long cid, String reason, String user, SheetStore store, Audit audit)
            throws InvalidSheetException {
        change(id, cid, ACTIONS.get("void"), reason == null ? "" : reason.strip(), user, store, audit, false, false);
    }

    /**
     * Settle one claim of the sheet as {@code user}, by exactly the rules of a single settle (it may go to
     * PENDING): refused (nothing written) as a single settle would be.
     */
    static void settle(String id, long cid, String user, SheetStore store, Audit audit) throws InvalidSheetException {
        change(id, cid, ACTIONS.get("settle"), "", user, store, audit, false, false);
    }

    /**
     * Check, without writing anything, that {@code user} may settle one claim of the sheet: throws the refusal a
     * single settle would give (going to PENDING is not a refusal).
     */
    static void checkSettle(String id, long cid, String user, SheetStore store, Audit audit)
            throws InvalidSheetException {
        change(id, cid, ACTIONS.get("settle"), "", user, store, audit, true, false);
    }

    /**
     * Settle a claim just split off by a part-settle, as {@code user}, by the rules of a single settle (it may go
     * to PENDING) except the four-eyes and proof rules, which were judged on the original claim beforehand
     * ({@link #checkSettle}). Settled one at a time: no batch.
     */
    static void settleSplitOff(String id, long cid, String user, SheetStore store, Audit audit)
            throws InvalidSheetException {
        change(id, cid, ACTIONS.get("settle"), "", user, store, audit, false, true);
        store.setClaimSettleBatch(id, cid, null);
    }

    /**
     * Re-settle a SETTLED claim (a steward's action, refused in a closed period): freeze it again at the
     * figure it would have today as an open claim bound by no statement, and audit CLAIM_RESETTLED.
     */
    private static void resettle(String id, long cid, String user, SheetStore store, Audit audit)
            throws InvalidSheetException {
        String status = store.claimStatus(id, cid);
        if (status == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        store.checkOpenPeriodOfClaim(id, cid);
        if (!"SETTLED".equals(status)) {
            throw new InvalidSheetException("Only a SETTLED claim can be re-settled; this one is " + status + ".");
        }
        String by = user == null ? null : user.trim();
        if (!"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward can re-settle a claim.");
        }
        SheetStore.Resettled r = store.resettleClaim(id, cid, by);
        if (r == null) {
            throw new InvalidSheetException("Only a SETTLED claim can be re-settled.");
        }
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        String line = AuditLines.claimLine(store.claimNumber(id, cid), "CLAIM_RESETTLED", id, user,
                "person=" + facts.person(), "amount=" + facts.amount(), "date=" + facts.date());
        audit.record(line + " old=" + (r.old() == null ? "n/a" : r.old()) + " new="
                + (r.now() == null ? "n/a" : r.now()));
        notifyWatchers(id, cid, user, store, audit);
    }

    /** Apply one transition to a claim, writing it and its audit line; a refusal throws before any write. */
    private static void change(String id, long cid, Transition t, String reason, String user, SheetStore store,
            Audit audit, boolean checkOnly, boolean judged) throws InvalidSheetException {
        change(id, cid, t, reason, user, store, audit, checkOnly, judged, null);
    }

    /**
     * {@link #change} settling as of {@code on} (null = as it stands): the frozen figure is the claim's due as it
     * stood at the end of that date, and CLAIM_SETTLED ends with on=&lt;date&gt;. A date after the sheet's today, or a
     * claim that did not exist then, is refused.
     */
    private static void change(String id, long cid, Transition t, String reason, String user, SheetStore store,
            Audit audit, boolean checkOnly, boolean judged, java.time.LocalDate on) throws InvalidSheetException {
        String status = store.claimStatus(id, cid);
        if (status == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        store.checkOpenPeriodOfClaim(id, cid);
        if (!t.from().contains(status)) {
            throw new InvalidSheetException("A " + status + " claim cannot be changed to " + t.to() + ".");
        }
        if ("SETTLED".equals(t.to()) && store.isDeferred(id, cid)) {
            throw new InvalidSheetException("A deferred claim cannot be settled until the sheet's today reaches its deferred-until date.");
        }
        if ("DELETED".equals(status) && "DRAFT".equals(t.to())) {
            java.time.LocalDate deletedOn = store.claimDeletedOn(id, cid);
            if (deletedOn == null || !deletedOn.equals(store.today(id))) {
                throw new InvalidSheetException("A deleted claim can be restored only on the day it was deleted.");
            }
            String corrected = store.claimCorrects(id, cid);
            Long pid = store.claimPersonId(id, cid);
            BigDecimal amount = store.claimAmountOf(id, cid);
            if (corrected != null && pid != null && amount != null
                    && amount.negate().compareTo(store.correctableRemaining(id, pid, corrected, cid)) > 0) {
                throw new InvalidSheetException("A correction may not exceed what remains of claim " + corrected + ".");
            }
        }
        String by = user == null ? null : user.trim();
        if (t.permission() != null) {
            Permissions.check(id, t.permission(), by, store, "Your role may not " + t.permission() + " a claim.");
        }
        if ("OPEN".equals(t.to()) && "DRAFT".equals(status) && store.claimPersonFlagged(id, cid)
                && !"steward".equals(store.role(id, by))) {
            // While a person's flag is in force, only a steward may open their claims.
            throw new InvalidSheetException("The person is flagged: only a steward can open their claims.");
        }
        if ("OPEN".equals(t.to()) && "DRAFT".equals(status)) {
            // A claim whose due is above the note threshold in force on its date needs a note to be opened.
            BigDecimal threshold = store.noteThreshold(id, store.claimDate(id, cid));
            String note = store.claimNote(id, cid);
            if (threshold != null && (note == null || note.isBlank())) {
                String due = store.claimDue(id, cid, store.rates(id));
                if (due != null && new BigDecimal(due).compareTo(threshold) > 0) {
                    throw new InvalidSheetException("A claim whose due is above the note threshold ("
                            + threshold.toPlainString() + ") needs a note before it can be opened.");
                }
            }
        }
        if ("OPEN".equals(t.to()) && "DRAFT".equals(status)) {
            // A period with a cap allows its person at most that many OPEN or PENDING claims in it.
            java.time.LocalDate dueBy = store.claimDueBy(id, cid);
            Long pid = store.claimPersonId(id, cid);
            if (dueBy != null && pid != null) {
                for (Period p : store.periods(id)) {
                    if (p.cap() != null && p.contains(dueBy) && store.openClaimsInPeriod(id, pid, p) >= p.cap()) {
                        throw new InvalidSheetException("The person already has " + p.cap()
                                + " open claims in the period " + p.name() + " (its cap).");
                    }
                }
            }
        }
        if ("OPEN".equals(t.to()) && "DRAFT".equals(status)) {
            // The sheet's maximum of open claims allows a person at most that many OPEN or PENDING claims.
            Integer max = store.maxOpen(id);
            Long pid = store.claimPersonId(id, cid);
            if (max != null && pid != null && store.openClaimsOf(id, pid) >= max) {
                throw new InvalidSheetException("The person already has " + max
                        + " open or pending claims (the sheet's maximum).");
            }
        }
        boolean reviewed = "REVIEW".equals(status) && "OPEN".equals(t.to());
        if (reviewed && !"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward can review a claim.");
        }
        if ("OPEN".equals(t.to()) && "DRAFT".equals(status)) {
            // A claim whose due is above the review threshold in force on its date goes to REVIEW instead.
            BigDecimal threshold = store.reviewThreshold(id, store.claimDate(id, cid));
            if (threshold != null) {
                String due = store.claimDue(id, cid, store.rates(id));
                if (due != null && new BigDecimal(due).compareTo(threshold) > 0) {
                    t = REVIEW;
                }
            }
        }
        String reversed = null;
        if ("SETTLED".equals(status)) {
            if (!"steward".equals(store.role(id, by))) {
                throw new InvalidSheetException("Only a steward can void a settled claim.");
            }
            java.time.LocalDate settledOn = store.claimSettledOn(id, cid);
            if (settledOn == null || store.today(id).isAfter(settledOn.plusDays(VOID_SETTLED_DAYS))) {
                throw new InvalidSheetException("A settled claim can be voided only within " + VOID_SETTLED_DAYS
                        + " days of its settlement.");
            }
            String frozen = store.claimDue(id, cid, store.rates(id));
            reversed = frozen == null ? "n/a" : frozen;
        }
        String voidReason = null;
        if ("VOID".equals(t.to())) {
            // While the sheet has void reasons, a void needs one of them.
            java.util.List<String> reasons = store.voidReasons(id);
            if (!reasons.isEmpty()) {
                if (reason.isEmpty()) {
                    throw new InvalidSheetException("A void needs a reason from the sheet's list.");
                }
                if (!reasons.contains(reason)) {
                    throw new InvalidSheetException("\"" + reason + "\" is not a void reason on this sheet.");
                }
                voidReason = reason;
            }
        }
        boolean decision = "PENDING".equals(status) && !"VOID".equals(t.to());
        if (decision) {
            if (!"steward".equals(store.role(id, by))
                    && (by == null || by.isEmpty() || !by.equals(store.claimPersonApprover(id, cid)))) {
                throw new InvalidSheetException("Only a steward or the person's approver can approve or reject a pending claim.");
            }
            if ("OPEN".equals(t.to())) {
                if (reason.isEmpty()) {
                    throw new InvalidSheetException("A rejection needs a reason.");
                }
                if (reason.length() > 2000) {
                    throw new InvalidSheetException("A reason must be at most 2000 characters.");
                }
            }
        }
        if ("SETTLED".equals(t.to()) && !judged) {
            String opener = store.claimOpenedBy(id, cid);
            if (opener != null && opener.equals(by)) {
                throw new InvalidSheetException(decision ? "The user who opened a claim cannot approve it."
                        : "The user who opened a claim cannot settle it.");
            }
            String editor = store.claimEditedBy(id, cid);
            if (editor != null && editor.equals(by)) {
                throw new InvalidSheetException(decision ? "The user who last edited a claim cannot approve it."
                        : "The user who last edited a claim cannot settle it.");
            }
            // A claim whose due is above the proof threshold in force for it (its person's grade's on its date when
            // one is set, else the sheet's) needs a proof first.
            // While the sheet's proof kinds are set, it needs at least one proof of each listed kind.
            BigDecimal threshold = store.claimProofThreshold(id, cid);
            if (threshold != null) {
                List<String> kinds = store.proofKindsSetting(id);
                int proofs = store.claimProofs(id, cid);
                Map<String, Integer> byKind = kinds.isEmpty() ? Map.of() : store.claimProofKinds(id, cid);
                List<String> missing = kinds.stream().filter(k -> byKind.getOrDefault(k, 0) == 0).toList();
                if (proofs == 0 || !missing.isEmpty()) {
                    String due = store.claimDue(id, cid, store.rates(id));
                    if (due != null && new BigDecimal(due).compareTo(threshold) > 0) {
                        if (proofs == 0) {
                            throw new InvalidSheetException("A claim whose due is above the proof threshold ("
                                    + threshold.toPlainString() + ") needs a proof before it can be "
                                    + (decision ? "approved." : "settled."));
                        }
                        throw new InvalidSheetException("A claim whose due is above the proof threshold ("
                                + threshold.toPlainString() + ") needs a proof of each kind ("
                                + String.join(", ", kinds) + ") before it can be "
                                + (decision ? "approved." : "settled."));
                    }
                }
            }
        }
        SheetStore.DueAsOf asOf = null;
        if (on != null && "SETTLED".equals(t.to())) {
            if (on.isAfter(store.today(id))) {
                throw new InvalidSheetException("A claim cannot be settled as of a date after the sheet's today.");
            }
            asOf = store.claimDueAsOf(id, cid, on);
            if (!asOf.existed()) {
                throw new InvalidSheetException("The claim did not yet exist on " + on + ".");
            }
        }
        if ("SETTLED".equals(t.to())) {
            BigDecimal limit = store.claimClerkLimit(id, cid);
            if (!decision && limit != null && !"steward".equals(store.role(id, by))) {
                String due = store.claimDue(id, cid, store.rates(id));
                if (due != null && new BigDecimal(due).compareTo(limit) > 0) {
                    // Above the clerk limit: the claim waits for a steward's approval.
                    t = PENDING;
                }
            }
        }
        if (checkOnly) {
            return;
        }
        boolean settledAsOf = asOf != null && "SETTLED".equals(t.to());
        boolean moved = settledAsOf ? store.setClaimStatus(id, cid, status, t.to(), by, asOf.due())
                : store.setClaimStatus(id, cid, status, t.to(), by);
        if (!moved) {
            throw new InvalidSheetException("A " + status + " claim cannot be changed to " + t.to() + ".");
        }
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        if (reviewed) {
            audit.record(AuditLines.line("CLAIM_REVIEWED", id, user, "person=" + facts.person(),
                    "amount=" + facts.amount(), "date=" + facts.date()));
        }
        // A voided claim keeps its number, so every line carries the number the claim has now.
        String number = store.claimNumber(id, cid);
        String line = AuditLines.claimLine(number, t.event(), id, user, "person=" + facts.person(),
                "amount=" + facts.amount(), "date=" + facts.date());
        if ("SETTLED".equals(t.to())) {
            String due = store.claimDue(id, cid, store.rates(id));
            line += " due=" + (due == null ? "n/a" : due);
            if (settledAsOf) {
                line += " on=" + on;
            }
        } else if ("CLAIM_REJECTED".equals(t.event())) {
            line += " reason=" + reason;
        } else if (reversed != null) {
            line += " reversed=" + reversed;
        }
        if (voidReason != null) {
            store.setClaimVoidReason(id, cid, voidReason);
            line += " reason=" + voidReason;
        }
        audit.record(line);
        if ("SETTLED".equals(t.to())) {
            notifyWatchers(id, cid, user, store, audit);
        }
    }

    /** One NOTIFY line per user watching the claim's person, in the order they started watching. */
    private static void notifyWatchers(String id, long cid, String user, SheetStore store, Audit audit) {
        Long pid = store.claimPersonId(id, cid);
        if (pid == null) {
            return;
        }
        String person = store.personName(id, pid);
        String number = store.claimNumber(id, cid);
        for (String watcher : store.watchers(id, pid)) {
            audit.record(AuditLines.line("NOTIFY", id, user, "user=" + watcher, "person=" + person,
                    "number=" + (number == null ? "n/a" : number)));
        }
    }
}
