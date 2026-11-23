package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.Locale;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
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
 *  records who opened the claim; that user cannot settle it (four eyes). Voiding keeps who opened it. A claim whose due-by falls
 *  inside a closed period cannot change status. A clerk (any user not assigned steward) settles only a
 *  claim whose due is at or below the sheet's clerk limit in force on its today (no limit: any; a due of n/a is within any);
 *  a claim above it goes PENDING instead. A steward other than its opener approves a PENDING claim (SETTLED,
 *  its live due fixed then); a steward rejects it (OPEN again). Opening, settling and voiding are
 *  only for the roles the sheet's permission matrix allows. A steward may void a SETTLED claim within 7 days of
 *  its settlement (the status log's last SETTLED date) by the sheet's today; its frozen due leaves every total. */
public class ApplyClaimAction {

    /** How many days after its settlement (by the sheet's today) a steward may still void a SETTLED claim. */
    static final int VOID_SETTLED_DAYS = 7;

    public void apply(@Val ClaimAction action, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            SheetRepository sheets, PersonRepository people, RateRepository rates, Out<ClaimNumber> numberOut, HttpServletRequest http,
            PeriodRepository periods, SheetRoleRepository roles, ClaimNumbering numbering) throws InvalidClaimException {
        numberOut.set(change(action, claim, sheet, repository, people, rates, Audit.user(http), periods, roles,
                numbering));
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

    /** The due the claim shows now (null: n/a). */
    static BigDecimal liveDue(Claim claim, Sheet sheet, PersonRepository people, RateRepository rates) {
        return people.findByIdAndSheetId(claim.getPersonId(), sheet.getId())
                .map(p -> Rate.pctOn(rates.findBySheetIdAndGrade(sheet.getId(), p.gradeOn(claim.getDate())),
                        p.gradeOn(claim.getDate()), claim.getDate()))
                .map(pct -> ClaimResponse.shownDue(claim, pct, sheet))
                .orElseGet(() -> claim.isBound() ? ClaimResponse.shownDue(claim, null, sheet) : null);
    }

    /** Make the change to the claim by {@code user} (or refuse it, changing nothing); the number to audit. */
    static ClaimNumber change(ClaimAction action, Claim claim, Sheet sheet, ClaimRepository repository,
            PersonRepository people, RateRepository rates, String user, PeriodRepository periods,
            SheetRoleRepository roles, ClaimNumbering numbering) throws InvalidClaimException {
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), switch (action) {
            case OPEN -> "opened";
            case SETTLE -> "settled";
            case APPROVE -> "approved";
            case REJECT -> "rejected";
            case VOID -> "voided";
        }, ClaimResponse.dueBy(claim, sheet));
        ClaimStatus status = claim.getStatus();
        if (!action.allowedFrom(status)) {
            throw new InvalidClaimException("A " + status + " claim cannot be "
                    + action.to().name().toLowerCase(Locale.ROOT) + ".");
        }
        if ((action == ClaimAction.SETTLE || action == ClaimAction.APPROVE) && claim.isDeferredOn(sheet.getToday())) {
            throw new InvalidClaimException("A claim deferred until " + claim.getDeferredUntil()
                    + " cannot be settled before then.");
        }
        if (action == ClaimAction.SETTLE && claim.getOpenedBy() != null && claim.getOpenedBy().equals(user)) {
            throw new InvalidClaimException("The user who opened a claim cannot settle it.");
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
        if ((action == ClaimAction.APPROVE || action == ClaimAction.REJECT) && !steward) {
            throw new InvalidClaimException("Only a steward can " + action.name().toLowerCase(Locale.ROOT)
                    + " a pending claim.");
        }
        if (action == ClaimAction.APPROVE && claim.getOpenedBy() != null && claim.getOpenedBy().equals(user)) {
            throw new InvalidClaimException("The user who opened a claim cannot approve it.");
        }
        if (action == ClaimAction.OPEN) {
            refuseIfNoteRequired(claim, sheet, people, rates);
        }
        boolean fixes = action == ClaimAction.SETTLE || action == ClaimAction.APPROVE;
        BigDecimal due = !fixes ? null
                : people.findByIdAndSheetId(claim.getPersonId(), sheet.getId())
                        .map(p -> Rate.pctOn(rates.findBySheetIdAndGrade(sheet.getId(), p.gradeOn(claim.getDate())), p.gradeOn(claim.getDate()),
                                claim.getDate()))
                        .map(pct -> ClaimResponse.shownDue(claim, pct, sheet))
                        .orElseGet(() -> claim.isBound() ? ClaimResponse.shownDue(claim, null, sheet) : null);
        if (fixes && claim.getProofs() == 0 && due != null) {
            BigDecimal threshold = sheet.proofThresholdOn(claim.getDate());
            if (threshold != null && due.compareTo(threshold) > 0) {
                throw new InvalidClaimException("A claim whose due is above the proof threshold (" + threshold
                        + ") cannot be " + (action == ClaimAction.SETTLE ? "settled" : "approved")
                        + " without a proof.");
            }
        }
        boolean pending = action == ClaimAction.SETTLE && sheet.getClerkLimit() != null && due != null
                && due.compareTo(sheet.getClerkLimit()) > 0 && !steward;
        switch (action) {
            case OPEN -> {
                claim.setNumber(numbering.next(sheet, ClaimResponse.dueBy(claim, sheet)));
                claim.setOpenedBy(user);
            }
            case VOID -> {
                // its number and who opened it are kept
            }
            case SETTLE -> {
                if (!pending) {
                    claim.setSettledDue(due);
                }
            }
            case APPROVE -> claim.setSettledDue(due);
            case REJECT -> {
                // open again: bound by the last statement again if it included the claim
            }
        }
        claim.setStatus(pending ? ClaimStatus.PENDING : action.to());
        ClaimLog.record(claim, sheet, people, rates, user);
        repository.save(claim);
        return new ClaimNumber(claim.getNumber());
    }
}
