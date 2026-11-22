package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Raise a claim's proofs count by one, of the kind chosen (a receipt when none), and write CLAIM_PROOF_ADDED ...
 * proofs=&lt;count&gt; (then kind=&lt;kind&gt; when one was chosen). A SETTLED or VOID
 * claim, or one dated in a closed period, is refused, changing nothing.
 */
public class ApplyClaimProof {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimProofChange change,
            ClaimRepository claims, PersonRepository people, PeriodRepository periods,
            Audit audit, Out<Claim> claimOut) throws ClaimNotFoundException, InvalidClaimException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        String sheetId = change.sheetId();
        Claim before = claims.find(sheetId, id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        ClosedPeriods.refuse(periods, sheetId, before.periodDate());
        if (before.status() == ClaimStatus.SETTLED || before.status() == ClaimStatus.VOID
                || !claims.addProof(sheetId, id, change.kind() == null ? "receipt" : change.kind())) {
            throw new InvalidClaimException("A " + before.status() + " claim cannot take a proof");
        }
        Claim claim = claims.find(sheetId, id).orElseThrow();
        audit.record(ClaimAudit.line("CLAIM_PROOF_ADDED", change.user(),
                people.find(sheetId, claim.personId()).orElseThrow(), claim) + " proofs=" + claim.proofs()
                + (change.kind() == null ? "" : " kind=" + change.kind()));
        claimOut.set(claim);
    }
}
