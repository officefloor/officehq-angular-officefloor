package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Assign a REVIEW claim to a user. Only a steward (assigned, or by a delegation in force) may; a
 *  claim in any other status is refused, changing nothing. */
public class ApplyReviewAssign {

    public void apply(@Val ReviewAssignee user, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            SheetRoleRepository roles, HttpServletRequest http) throws InvalidClaimException {
        if (!SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), Audit.user(http)))) {
            throw new InvalidClaimException("Only a steward can assign a review.");
        }
        if (claim.getStatus() != ClaimStatus.REVIEW) {
            throw new InvalidClaimException("Only a REVIEW claim can be assigned for review; this one is "
                    + claim.getStatus() + ".");
        }
        claim.setReviewAssigned(user.value());
        repository.save(claim);
    }
}
