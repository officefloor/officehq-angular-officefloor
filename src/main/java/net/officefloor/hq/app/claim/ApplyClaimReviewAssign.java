package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Assign a REVIEW claim to a user for review and write REVIEW_ASSIGNED ... user=<user>. A claim in any other status
 * is refused, changing nothing.
 */
public class ApplyClaimReviewAssign {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimReviewAssignChange change,
            ClaimRepository claims, PersonRepository people, Audit audit, Out<Claim> claimOut)
            throws ClaimNotFoundException, InvalidClaimException {
        long id = ApplyClaimUnlock.parse(claimId);
        String sheetId = change.sheetId();
        Claim before = claims.find(sheetId, id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        if (before.status() != ClaimStatus.REVIEW) {
            throw new InvalidClaimException("A " + before.status() + " claim cannot be assigned for review");
        }
        if (!claims.assignReview(sheetId, id, change.assignee())) {
            throw new InvalidClaimException("Only a REVIEW claim can be assigned for review");
        }
        Claim claim = claims.find(sheetId, id).orElseThrow();
        audit.record(ClaimAudit.line("REVIEW_ASSIGNED", change.user(),
                people.find(sheetId, claim.personId()).orElseThrow(), claim) + " user=" + change.assignee());
        claimOut.set(claim);
    }
}
