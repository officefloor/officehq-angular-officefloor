package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Waive the late charge of an OPEN or PENDING claim and write CLAIM_WAIVED ...: it bears no late charge from then on.
 * A claim in any other status, or one already waived, is refused, changing nothing.
 */
public class ApplyClaimWaive {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimWaiveChange change,
            ClaimRepository claims, PersonRepository people, Audit audit, Rollup rollup, Out<Claim> claimOut)
            throws ClaimNotFoundException, InvalidClaimException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        String sheetId = change.sheetId();
        Claim before = claims.find(sheetId, id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        if (!before.status().isOpen()) {
            throw new InvalidClaimException("A " + before.status() + " claim's late charge cannot be waived");
        }
        if (before.waived()) {
            throw new InvalidClaimException("The claim's late charge is already waived");
        }
        Rollup.Snapshot figures = rollup.snapshot(sheetId);
        if (!claims.waive(sheetId, id)) {
            throw new InvalidClaimException("Only an OPEN or PENDING claim's late charge can be waived");
        }
        Claim claim = claims.find(sheetId, id).orElseThrow();
        audit.record(ClaimAudit.line("CLAIM_WAIVED", change.user(),
                people.find(sheetId, claim.personId()).orElseThrow(), claim));
        rollup.record(sheetId, change.user(), figures);
        claimOut.set(claim);
    }
}
