package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Set a DRAFT, OPEN or PENDING claim's due-by directly; only a steward may. The due-by then stays as
 *  set (a holiday added later does not move it); overdue, the late charge, grace and the claim's period
 *  follow it. Anyone else, any other status, or a claim whose old or new due-by falls in a closed period
 *  is refused, changing nothing. */
public class ApplyDueBy {

    public void apply(@Val DueBySetting setting, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            PeriodRepository periods, SheetRoleRepository roles, HttpServletRequest http,
            Out<DueByBefore> beforeOut) throws InvalidClaimException {
        if (!SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), Audit.user(http)))) {
            throw new InvalidClaimException("Only a steward can set a claim's due-by.");
        }
        ClaimStatus status = claim.getStatus();
        if (status != ClaimStatus.DRAFT && status != ClaimStatus.OPEN && status != ClaimStatus.PENDING) {
            throw new InvalidClaimException("Only a DRAFT, OPEN or PENDING claim can have its due-by set; this one is "
                    + status + ".");
        }
        LocalDate old = ClaimResponse.dueBy(claim, sheet);
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "edited", old);
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "edited", setting.dueBy());
        claim.setDueBy(setting.dueBy());
        claim.setDueBySet(true);
        repository.save(claim);
        beforeOut.set(new DueByBefore(old));
    }
}
