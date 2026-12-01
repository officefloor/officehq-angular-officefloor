package net.officefloor.hq.app.audit;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimNotFoundException;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/** Reads a claim's timeline from the audit file (it is not a second record): newest first, the sheet's lines
 * carrying the claim's number; for a claim with no number, the lines (carrying no number) naming its person,
 * amount and date together. */
public class LoadClaimTimeline {
    public void load(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId, Audit audit,
            ClaimRepository claims, PersonRepository people, Out<AuditLinesResponse> out) throws ClaimNotFoundException {
        String id = sheetId.trim();
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        ClaimResponse claim = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        String person = people.find(id, claim.personId()).map(p -> p.name()).orElse("");
        out.set(new AuditLinesResponse(audit.claimLines(id, claim.number(), person, claim.amount(), claim.date())));
    }
}
