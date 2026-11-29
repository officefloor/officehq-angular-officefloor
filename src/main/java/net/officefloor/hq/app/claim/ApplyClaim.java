package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Gives the loaded claim the edited values and saves them; a blank date means the sheet's today. */
public class ApplyClaim {
    public void apply(@Val ValidClaim request, @Val Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response) {
        var date = request.date() != null ? request.date() : repository.today(claim.sheetId());
        Claim edited = new Claim(claim.id(), claim.sheetId(), claim.personId(), request.amount(), date,
                request.note(), claim.status(), claim.number(),
                claim.settledDue(), claim.openedBy(), claim.stated(), claim.statedDue());
        repository.update(edited);
        response.set(ClaimResponse.from(edited));
    }
}
