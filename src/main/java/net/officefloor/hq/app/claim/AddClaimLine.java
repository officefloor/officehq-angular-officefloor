package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.variable.Val;

/**
 * Keeps the line on the claim and makes the claim's amount its lines' quantities times unit amounts added up;
 * adding a line counts as editing the claim (the signed-in user is its last editor). The claim as it now is goes on.
 */
public class AddClaimLine {
    public Claim apply(@Val Claim claim, @Val ValidClaimLine line, ClaimLines lines, ClaimRepository repository,
            HttpServletRequest http) {
        long amount = lines.add(claim.id(), line.label(), line.qty(), line.unitCents());
        Claim updated = claim.withAmountUnbound(amount);
        repository.update(updated);
        repository.setEditedBy(claim.id(), AuditLine.user(http));
        return updated;
    }
}
