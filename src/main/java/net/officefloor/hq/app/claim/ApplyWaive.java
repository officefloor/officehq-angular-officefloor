package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Waive an OPEN or PENDING claim's late charge: it bears none from then on, whatever its overdue
 *  state. Only a steward waives; a claim in any other status, or one already waived, is refused,
 *  changing nothing. */
public class ApplyWaive {

    public void apply(@Val Claim claim, @Val Sheet sheet, ClaimRepository repository, SheetRoleRepository roles,
            HttpServletRequest http) throws InvalidClaimException {
        if (!SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), Audit.user(http)))) {
            throw new InvalidClaimException("Only a steward can waive a claim's late charge.");
        }
        if (!claim.getStatus().isOpen()) {
            throw new InvalidClaimException("Only an OPEN or PENDING claim's late charge can be waived; this one is "
                    + claim.getStatus() + ".");
        }
        if (claim.isWaived()) {
            throw new InvalidClaimException("This claim's late charge is already waived.");
        }
        claim.setWaived(true);
        repository.save(claim);
    }
}
