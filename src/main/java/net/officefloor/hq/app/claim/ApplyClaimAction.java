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
 *  records who opened the claim; that user cannot settle it (four eyes). Voiding keeps who opened it. A claim dated
 *  inside a closed period cannot change status. A clerk (any user not assigned steward) settles only a
 *  claim whose due is at or below the sheet's clerk limit (no limit: any; a due of n/a is within any). */
public class ApplyClaimAction {

    public void apply(@Val ClaimAction action, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            SheetRepository sheets, PersonRepository people, RateRepository rates, Out<ClaimNumber> numberOut, HttpServletRequest http,
            PeriodRepository periods, SheetRoleRepository roles, ClaimNumbering numbering) throws InvalidClaimException {
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), switch (action) {
            case OPEN -> "opened";
            case SETTLE -> "settled";
            case VOID -> "voided";
        }, claim.getDate());
        ClaimStatus status = claim.getStatus();
        if (!action.allowedFrom(status)) {
            throw new InvalidClaimException("A " + status + " claim cannot be "
                    + action.to().name().toLowerCase(Locale.ROOT) + ".");
        }
        String user = Audit.user(http);
        if (action == ClaimAction.SETTLE && claim.getOpenedBy() != null && claim.getOpenedBy().equals(user)) {
            throw new InvalidClaimException("The user who opened a claim cannot settle it.");
        }
        BigDecimal due = action != ClaimAction.SETTLE ? null
                : people.findByIdAndSheetId(claim.getPersonId(), sheet.getId())
                        .map(p -> Rate.pctOn(rates.findBySheetIdAndGrade(sheet.getId(), p.gradeOn(claim.getDate())), p.gradeOn(claim.getDate()),
                                claim.getDate()))
                        .map(pct -> ClaimResponse.shownDue(claim, pct, sheet.getFloor(), sheet.getTerms(),
                                sheet.getToday(), sheet.getLatePct(), sheet.policyDateInForce()))
                        .orElseGet(() -> claim.isStated() ? ClaimResponse.shownDue(claim, null, sheet.getFloor(),
                                sheet.getTerms(), sheet.getToday(), sheet.getLatePct(), sheet.policyDateInForce()) : null);
        if (action == ClaimAction.SETTLE && sheet.getClerkLimit() != null && due != null
                && due.compareTo(sheet.getClerkLimit()) > 0
                && !SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), user))) {
            throw new InvalidClaimException("A clerk can settle a claim only when its due is at or below the clerk limit ("
                    + sheet.getClerkLimit().setScale(2).toPlainString() + ").");
        }
        switch (action) {
            case OPEN -> {
                claim.setNumber(numbering.next(sheet, claim.getDate()));
                claim.setOpenedBy(user);
            }
            case VOID -> {
                // its number and who opened it are kept
            }
            case SETTLE -> claim.setSettledDue(due);
        }
        claim.setStatus(action.to());
        repository.save(claim);
        numberOut.set(new ClaimNumber(claim.getNumber()));
    }
}
