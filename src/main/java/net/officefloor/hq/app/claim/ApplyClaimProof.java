package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Raises a claim's proofs count by one (of the kind chosen, a receipt when none is) and writes CLAIM_PROOF_ADDED,
 * with kind=<kind> at its end when a kind was chosen. A SETTLED or VOID claim, or a claim
 * in a closed period, is refused and nothing is written.
 */
public class ApplyClaimProof {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimProof change, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
            Audit audit, PeriodRepository periods, Out<ClaimResponse> claim)
            throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        ClosedPeriods.refuse(periods, id, current);
        // locks the claim row, and only while it is not SETTLED or VOID
        int proofs = claims.addProof(id, cid, "photo".equals(change.kind()));
        if (proofs < 0) {
            String now = claims.find(id, cid).map(ClaimResponse::status).orElse(current.status());
            throw new InvalidClaimException("A proof cannot be added to a " + now + " claim.");
        }
        ClaimResponse changed = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        String name = people.name(id, changed.personId()).orElse("");
        List<String> fields = new ArrayList<>(
                List.of("person=" + name, "amount=" + changed.amount(), "date=" + changed.date()));
        if (changed.number() != null) {
            fields.add("number=" + changed.number());
        }
        fields.add("proofs=" + proofs);
        if (change.kind() != null) {
            fields.add("kind=" + change.kind());
        }
        audit.change("CLAIM_PROOF_ADDED", id, change.user(), fields.toArray(String[]::new));
        claim.set(changed);
    }
}
