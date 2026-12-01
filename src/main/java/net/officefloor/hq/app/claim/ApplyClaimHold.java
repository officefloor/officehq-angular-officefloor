package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Hold or release an OPEN or PENDING claim (a toggle). Holding writes CLAIM_HELD, releasing CLAIM_RELEASED, then
 * the rollup of any figures that moved. A claim in any other status is refused and nothing is written.
 */
public class ApplyClaimHold {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimHold change, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
            Audit audit, Rollup rollup, Out<ClaimResponse> claim)
            throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        if (!claims.lock(id, cid)) {
            throw new ClaimNotFoundException(id, claimId);
        }
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        if (!"OPEN".equals(current.status()) && !"PENDING".equals(current.status())) {
            throw new InvalidClaimException(
                    "Only an OPEN or PENDING claim can be held or released; this one is " + current.status() + ".");
        }
        boolean hold = !current.held();
        Rollup.Snapshot before = rollup.take(id);
        if (!claims.setHeld(id, cid, hold)) {
            throw new InvalidClaimException("The claim cannot be " + (hold ? "held." : "released."));
        }
        ClaimResponse changed = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        String name = people.name(id, changed.personId()).orElse("");
        List<String> fields = new ArrayList<>(
                List.of("person=" + name, "amount=" + changed.amount(), "date=" + changed.date()));
        if (changed.number() != null) {
            fields.add("number=" + changed.number());
        }
        audit.change(hold ? "CLAIM_HELD" : "CLAIM_RELEASED", id, change.user(), fields.toArray(String[]::new));
        rollup.record(id, change.user(), before);
        claim.set(changed);
    }
}
