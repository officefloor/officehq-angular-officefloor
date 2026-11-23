package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Add a line to a DRAFT claim: the claim's amount becomes its lines' amounts added up. Adding a line
 *  is an edit of the claim: a claim that is not a DRAFT, whose due-by falls inside a closed period, or
 *  that another user's open editor locks, is refused; the user becomes the claim's last editor. */
public class ApplyClaimLine {

    public void apply(@Val ClaimLine line, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            PeriodRepository periods, HttpServletRequest http) throws InvalidClaimException {
        if (claim.getStatus() != ClaimStatus.DRAFT) {
            throw new InvalidClaimException("Only a draft claim can have lines added.");
        }
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "edited", ClaimResponse.dueBy(claim, sheet));
        String user = Audit.user(http);
        if (claim.isLockedByOther(user)) {
            throw new InvalidClaimException("The claim is being edited by " + claim.getLockedBy() + ".");
        }
        claim.addLine(line);
        claim.setEditedBy(user);
        repository.save(claim);
    }
}
