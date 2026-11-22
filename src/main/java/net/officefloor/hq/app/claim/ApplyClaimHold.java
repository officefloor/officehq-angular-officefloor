package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Toggle the hold on an OPEN or PENDING claim: hold it (CLAIM_HELD ...) when not held, else release it (CLAIM_RELEASED ...).
 * While held, and not bound by a statement, it counts in no live total. A claim in any other status is refused, changing nothing.
 */
public class ApplyClaimHold {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimHoldChange change,
            ClaimRepository claims, PersonRepository people, Audit audit, Rollup rollup, Out<Claim> claimOut)
            throws ClaimNotFoundException, InvalidClaimException {
        long id = ApplyClaimUnlock.parse(claimId);
        String sheetId = change.sheetId();
        Claim before = claims.find(sheetId, id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        if (!before.status().isOpen()) {
            throw new InvalidClaimException("A " + before.status() + " claim cannot be held or released");
        }
        boolean hold = !before.held();
        Rollup.Snapshot figures = rollup.snapshot(sheetId);
        if (!claims.hold(sheetId, id, hold)) {
            throw new InvalidClaimException("Only an OPEN or PENDING claim can be held or released");
        }
        Claim claim = claims.find(sheetId, id).orElseThrow();
        audit.record(ClaimAudit.line(hold ? "CLAIM_HELD" : "CLAIM_RELEASED", change.user(),
                people.find(sheetId, claim.personId()).orElseThrow(), claim));
        rollup.record(sheetId, change.user(), figures);
        claimOut.set(claim);
    }
}
