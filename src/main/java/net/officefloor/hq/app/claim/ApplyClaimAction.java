package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.history.SheetHistories;
import net.officefloor.hq.app.history.SheetState;
import java.util.List;
import java.util.Locale;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;

/** Change the claim's status, refusing a change its current status does not allow. Opening gives the
 *  claim the sheet's next number; voiding keeps it (a number is never reused). Settling fixes the claim's due as it shows: the figure a statement bound it to, else what its
 *  person's grade's rate in force on the claim's date gives, at least the sheet's floor (left unfixed when none is),
 *  plus its late charge while it is overdue (frozen in). Opening
 *  records who opened the claim; that user cannot settle it (four eyes), nor can the user who last edited it
 *  (claim form or amount entry). Voiding keeps who opened it. A claim whose due-by falls
 *  inside a closed period cannot change status. A clerk (any user not assigned steward) settles only a
 *  claim whose due is at or below the sheet's clerk limit in force on its today (no limit: any; a due of n/a is within any);
 *  a claim above it goes PENDING instead. A steward other than its opener approves a PENDING claim (SETTLED,
 *  its live due fixed then); a steward rejects it (OPEN again). The user named as the claim's person's approver may approve or
 *  reject it as a steward may. Opening, settling and voiding are
 *  only for the roles the sheet's permission matrix allows. A steward may void a SETTLED claim within 7 days of
 *  its settlement (the status log's last SETTLED date) by the sheet's today; its frozen due leaves every total. */
public class ApplyClaimAction {

    /** How many days after its settlement (by the sheet's today) a steward may still void a SETTLED claim. */
    static final int VOID_SETTLED_DAYS = 7;

    public void apply(@Val ClaimAction action, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            SheetRepository sheets, PersonRepository people, RateRepository rates, Out<ClaimNumber> numberOut, HttpServletRequest http,
            PeriodRepository periods, SheetRoleRepository roles, ClaimNumbering numbering, @Val ClaimReason reason,
            @Val SettleAsOf asOf, SheetHistories histories)
            throws InvalidClaimException {
        if (action == ClaimAction.VOID) {
            refuseIfVoidReasonMissing(reason, sheet);
        }
        if (action == ClaimAction.SETTLE && asOf.date() != null) {
            BigDecimal due = dueAsOf(claim, sheet, asOf.date(), histories);
            String user = Audit.user(http);
            refuse(action, claim, sheet, people, rates, user, periods, roles);
            numberOut.set(make(action, claim, sheet, repository, people, rates, user, periods, roles, numbering,
                    true, due));
            return;
        }
        numberOut.set(change(action, claim, sheet, repository, people, rates, Audit.user(http), periods, roles,
                numbering));
        if (action == ClaimAction.VOID && !reason.value().isEmpty()) {
            claim.setVoidReason(reason.value());
            repository.save(claim);
        }
    }

    /** While the sheet's list of void reasons is not empty, a void needs a reason from it; one given
     *  while the list is empty is refused too. */
    static void refuseIfVoidReasonMissing(ClaimReason reason, Sheet sheet) throws InvalidClaimException {
        List<String> list = sheet.getVoidReasons();
        String given = reason == null ? "" : reason.value();
        if (list.isEmpty()) {
            if (!given.isEmpty()) {
                throw new InvalidClaimException("The sheet has no void reasons to choose from.");
            }
            return;
        }
        if (given.isEmpty()) {
            throw new InvalidClaimException("Choose the reason the claim is voided.");
        }
        if (!list.contains(given)) {
            throw new InvalidClaimException("\"" + given + "\" is not one of the sheet's void reasons.");
        }
    }

    /** Whether {@code user} is the approver named on the claim's person, who may approve or reject
     *  the person's PENDING claims as a steward may. */
    static boolean isApprover(Claim claim, Sheet sheet, PersonRepository people, String user) {
        if (user == null || claim.getPersonId() == null) {
            return false;
        }
        Person person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).orElse(null);
        return person != null && user.equals(person.getApprover());
    }

    /** Refuse opening a claim of a person whose flag is in force on the sheet's today, unless the user
     *  is a steward. */
    static void refuseIfFlagged(Claim claim, Sheet sheet, PersonRepository people, boolean steward)
            throws InvalidClaimException {
        if (steward) {
            return;
        }
        Person person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).orElse(null);
        if (person != null && person.flaggedOn(sheet.getToday())) {
            throw new InvalidClaimException(person.getName() + " is flagged (" + person.flagShownOn(sheet.getToday())
                    + "): only a steward may open their claims.");
        }
    }

    /** Refuse opening a claim with an empty note whose live due is above the sheet's note threshold in
     *  force on its date (no threshold: any; a due of n/a is within any). */
    static void refuseIfNoteRequired(Claim claim, Sheet sheet, PersonRepository people, RateRepository rates)
            throws InvalidClaimException {
        BigDecimal threshold = sheet.noteThresholdOn(claim.getDate());
        if (threshold == null || (claim.getNote() != null && !claim.getNote().isBlank())) {
            return;
        }
        BigDecimal due = liveDue(claim, sheet, people, rates);
        if (due != null && due.compareTo(threshold) > 0) {
            throw new InvalidClaimException("A claim whose due is above the note threshold (" + threshold
                    + ") cannot be opened without a note.");
        }
    }

    /** Whether opening the claim sends it to REVIEW: its live due is above the sheet's review threshold
     *  in force on its date (no threshold: never; a due of n/a is within any). */
    static boolean needsReview(Claim claim, Sheet sheet, PersonRepository people, RateRepository rates) {
        BigDecimal threshold = sheet.reviewThresholdOn(claim.getDate());
        if (threshold == null) {
            return false;
        }
        BigDecimal due = liveDue(claim, sheet, people, rates);
        return due != null && due.compareTo(threshold) > 0;
    }

    /** The due the claim shows now (null: n/a). */
    static BigDecimal liveDue(Claim claim, Sheet sheet, PersonRepository people, RateRepository rates) {
        Person person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).orElse(null);
        String grade = person == null ? null : person.gradeOn(claim.getDate());
        BigDecimal pct = person == null ? null
                : Rate.pctFor(rates.findInForce(sheet.getId()), grade, claim);
        if (pct == null) {
            return claim.isBound() ? ClaimResponse.shownDue(claim, null, sheet, grade) : null;
        }
        return ClaimResponse.shownDue(claim, pct, sheet, grade);
    }

    /** Refuse the change to the claim by {@code user} that {@link #change} would refuse, changing nothing
     *  (going PENDING is not a refusal). */
    static void refuse(ClaimAction action, Claim claim, Sheet sheet, PersonRepository people, RateRepository rates,
            String user, PeriodRepository periods, SheetRoleRepository roles) throws InvalidClaimException {
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), switch (action) {
            case OPEN -> "opened";
            case SETTLE -> "settled";
            case APPROVE -> "approved";
            case REJECT -> "rejected";
            case VOID -> "voided";
            case DELETE -> "deleted";
            case RESTORE -> "restored";
            case REVIEW -> "reviewed";
        }, ClaimResponse.dueBy(claim, sheet));
        ClaimStatus status = claim.getStatus();
        if (!action.allowedFrom(status)) {
            throw new InvalidClaimException("A " + status + " claim cannot be "
                    + action.to().name().toLowerCase(Locale.ROOT) + ".");
        }
        if (action == ClaimAction.RESTORE) {
            java.time.LocalDate deleted = claim.lastLoggedOn(ClaimStatus.DELETED);
            if (deleted == null || !deleted.equals(sheet.getToday())) {
                throw new InvalidClaimException("A deleted claim can be restored only on the day it was deleted.");
            }
        }
        if ((action == ClaimAction.SETTLE || action == ClaimAction.APPROVE) && claim.isDeferredOn(sheet.getToday())) {
            throw new InvalidClaimException("A claim deferred until " + claim.getDeferredUntil()
                    + " cannot be settled before then.");
        }
        if (action == ClaimAction.SETTLE && claim.getOpenedBy() != null && claim.getOpenedBy().equals(user)) {
            throw new InvalidClaimException("The user who opened a claim cannot settle it.");
        }
        if ((action == ClaimAction.SETTLE || action == ClaimAction.APPROVE) && claim.getEditedBy() != null
                && claim.getEditedBy().equals(user)) {
            throw new InvalidClaimException("The user who last edited a claim cannot "
                    + (action == ClaimAction.SETTLE ? "settle" : "approve") + " it.");
        }
        String role = roles.roleOf(sheet.getId(), user);
        boolean steward = SheetRole.STEWARD.equals(role);
        String perm = switch (action) {
            case OPEN -> "open";
            case SETTLE -> "settle";
            case VOID -> "void";
            default -> null;
        };
        if (perm != null && !sheet.allows(perm, role)) {
            throw new InvalidClaimException("A " + role + " may not " + perm + " a claim on this sheet.");
        }
        if (action == ClaimAction.VOID && status == ClaimStatus.SETTLED) {
            if (!steward) {
                throw new InvalidClaimException("Only a steward can void a settled claim.");
            }
            java.time.LocalDate settled = claim.settledOn();
            if (settled == null || sheet.getToday().isAfter(settled.plusDays(VOID_SETTLED_DAYS))) {
                throw new InvalidClaimException("A settled claim can be voided only within " + VOID_SETTLED_DAYS
                        + " days of its settlement.");
            }
        }
        if (action == ClaimAction.REVIEW && !steward) {
            throw new InvalidClaimException("Only a steward can review a claim.");
        }
        if ((action == ClaimAction.APPROVE || action == ClaimAction.REJECT) && !steward
                && !isApprover(claim, sheet, people, user)) {
            throw new InvalidClaimException("Only a steward can " + action.name().toLowerCase(Locale.ROOT)
                    + " a pending claim.");
        }
        if (action == ClaimAction.APPROVE && claim.getOpenedBy() != null && claim.getOpenedBy().equals(user)) {
            throw new InvalidClaimException("The user who opened a claim cannot approve it.");
        }
        if (action == ClaimAction.OPEN) {
            refuseIfFlagged(claim, sheet, people, steward);
            refuseIfNoteRequired(claim, sheet, people, rates);
        }
        boolean fixes = action == ClaimAction.SETTLE || action == ClaimAction.APPROVE;
        BigDecimal due = !fixes ? null
                : liveDue(claim, sheet, people, rates);
        java.util.List<String> kinds = sheet.proofKindList();
        boolean lacksKind = kinds.stream().anyMatch(k -> claim.proofsOf(k) == 0);
        if (fixes && (claim.getProofs() == 0 || lacksKind) && due != null) {
            Person owner = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).orElse(null);
            BigDecimal threshold = sheet.proofThresholdFor(
                    owner == null ? null : owner.gradeOn(claim.getDate()), claim.getDate());
            if (threshold != null && due.compareTo(threshold) > 0) {
                String verb = action == ClaimAction.SETTLE ? "settled" : "approved";
                if (claim.getProofs() == 0) {
                    throw new InvalidClaimException("A claim whose due is above the proof threshold (" + threshold
                            + ") cannot be " + verb + " without a proof.");
                }
                throw new InvalidClaimException("A claim whose due is above the proof threshold (" + threshold
                        + ") cannot be " + verb + " without a proof of each kind: " + String.join(", ", kinds) + ".");
            }
        }
    }

    /** Make the change to the claim by {@code user} (or refuse it, changing nothing); the number to audit. */
    static ClaimNumber change(ClaimAction action, Claim claim, Sheet sheet, ClaimRepository repository,
            PersonRepository people, RateRepository rates, String user, PeriodRepository periods,
            SheetRoleRepository roles, ClaimNumbering numbering) throws InvalidClaimException {
        refuse(action, claim, sheet, people, rates, user, periods, roles);
        return make(action, claim, sheet, repository, people, rates, user, periods, roles, numbering);
    }

    /** The due the claim showed at the end of {@code date} (null: n/a), as the as-of view works it out
     *  (see {@link SheetHistories#asOf}); refused when the date is after the sheet's today or the claim
     *  was not on the sheet then. */
    static BigDecimal dueAsOf(Claim claim, Sheet sheet, LocalDate date, SheetHistories histories)
            throws InvalidClaimException {
        if (date.isAfter(sheet.getToday())) {
            throw new InvalidClaimException("A claim cannot be settled as of a date after the sheet's today ("
                    + sheet.getToday() + ").");
        }
        SheetState state = histories.asOf(sheet, date);
        Claim then = state.claims.stream().filter(c -> claim.getId().equals(c.getId())).findFirst().orElse(null);
        if (then == null) {
            throw new InvalidClaimException("The claim did not exist on " + date + ".");
        }
        Person person = then.getPersonId() == null ? null : state.person(then.getPersonId());
        String grade = person == null ? null : person.gradeOn(then.getDate());
        BigDecimal pct = person == null ? null : Rate.pctFor(state.rates, grade, then);
        if (pct == null) {
            return then.isBound() ? ClaimResponse.shownDue(then, null, state.sheet, grade) : null;
        }
        return ClaimResponse.shownDue(then, pct, state.sheet, grade);
    }

    /** Give the claim, as it is settled, the next number in its sequence (by the date that places it now),
     *  unless it already has one (a claim numbered before numbering moved to settlement keeps it). */
    static void numberAtSettlement(Claim claim, Sheet sheet, ClaimNumbering numbering) {
        if (claim.getNumber() == null) {
            claim.setNumber(numbering.next(sheet, ClaimResponse.dueBy(claim, sheet)));
        }
    }

    /** Make the change to the claim by {@code user}, already checked by {@link #refuse}; the number to audit. */
    static ClaimNumber make(ClaimAction action, Claim claim, Sheet sheet, ClaimRepository repository,
            PersonRepository people, RateRepository rates, String user, PeriodRepository periods,
            SheetRoleRepository roles, ClaimNumbering numbering) throws InvalidClaimException {
        return make(action, claim, sheet, repository, people, rates, user, periods, roles, numbering, false, null);
    }

    /** As {@link #make(ClaimAction, Claim, Sheet, ClaimRepository, PersonRepository, RateRepository, String,
     *  PeriodRepository, SheetRoleRepository, ClaimNumbering)}; with {@code fixed} a settle fixes
     *  {@code fixedDue} (the due as of a date) instead of the live due. */
    static ClaimNumber make(ClaimAction action, Claim claim, Sheet sheet, ClaimRepository repository,
            PersonRepository people, RateRepository rates, String user, PeriodRepository periods,
            SheetRoleRepository roles, ClaimNumbering numbering, boolean fixed, BigDecimal fixedDue)
            throws InvalidClaimException {
        if (action == ClaimAction.OPEN || action == ClaimAction.REVIEW) {
            ClosedPeriods.refuseIfOverCap(periods, repository, sheet, claim);
        }
        if (action == ClaimAction.OPEN) {
            ClosedPeriods.refuseIfOverMaxOpen(repository, sheet, claim);
        }
        boolean steward = SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), user));
        BigDecimal due = fixed && action == ClaimAction.SETTLE ? fixedDue
                : action == ClaimAction.SETTLE || action == ClaimAction.APPROVE
                ? liveDue(claim, sheet, people, rates) : null;
        BigDecimal clerkLimit = null;
        if (action == ClaimAction.SETTLE && due != null && !steward) {
            Person limitOwner = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).orElse(null);
            clerkLimit = sheet.clerkLimitFor(limitOwner == null ? null : limitOwner.gradeOn(sheet.getToday()),
                    claim.getDate()); // the limit in force on the claim's own date
        }
        boolean pending = clerkLimit != null && due.compareTo(clerkLimit) > 0;
        boolean review = action == ClaimAction.OPEN && needsReview(claim, sheet, people, rates);
        switch (action) {
            case OPEN -> claim.setOpenedBy(user);
            case REVIEW -> {
                // it is numbered when settled
            }
            case VOID -> {
                // its number (if settled) and who opened it are kept
            }
            case SETTLE -> {
                if (!pending) {
                    claim.setSettledDue(due);
                    numberAtSettlement(claim, sheet, numbering);
                }
            }
            case APPROVE -> {
                claim.setSettledDue(due);
                numberAtSettlement(claim, sheet, numbering);
            }
            case DELETE, RESTORE -> {
                // only its status changes
            }
            case REJECT -> {
                // open again: bound by the last statement again if it included the claim
            }
        }
        claim.setStatus(pending ? ClaimStatus.PENDING : review ? ClaimStatus.REVIEW : action.to());
        if (review) {
            claim.setReviewDay(sheet.getToday());
        }
        if (pending) {
            claim.setPendingDay(sheet.getToday());
        }
        ClaimLog.record(claim, sheet, people, rates, user);
        repository.save(claim);
        return new ClaimNumber(claim.getNumber());
    }
}
