package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Assigns a REVIEW claim of the sheet to a user (a steward only, a delegate acting as one included): records the user
 * on the claim and writes REVIEW_ASSIGNED naming the claim and ending {@code user=<user>}, then publishes the sheet.
 * A claim in any other status, or a user who is not a steward, is refused, writing nothing.
 */
public class ApplyReviewAssign {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ValidReviewAssign assign, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user,
            SheetAudit audit, SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimStatusException {
        String id = SheetIds.valid(sheetId);
        long cid = Ids.parse(claimId);
        repository.lockSheet(id);
        ClaimStatus current = cid < 0 ? null : repository.claimStatus(id, cid);
        if (current == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        String by = user == null ? "" : user.trim();
        if (!"steward".equals(repository.role(id, by))) {
            throw new InvalidClaimStatusException("Only a steward can assign a review", true);
        }
        if (current != ClaimStatus.REVIEW) {
            throw new InvalidClaimStatusException("A " + current + " claim cannot be assigned for review", true);
        }
        if (!repository.setReviewAssigned(id, cid, assign.user())) {
            throw new InvalidClaimStatusException("A " + current + " claim cannot be assigned for review", true);
        }
        StoredClaim claim = repository.claim(id, cid);
        audit.claimEvent(id, user, "REVIEW_ASSIGNED", claim.person(), claim.amount(), claim.date(), claim.number(),
                " user=" + assign.user());
        sheet.set(repository.find(id));
    }
}
