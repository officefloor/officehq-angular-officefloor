package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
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
 * Share a claim with another person on the sheet: they hold the share percent of its due. The claim's own person,
 * a person already holding a share of it, shares adding up to more than 100.00, and a SETTLED, VOID or DELETED
 * claim are refused and nothing is written. CLAIM_SHARED is written, then the rollup of any figures that moved.
 */
public class ApplyClaimShare {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimShareChange change, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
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
        claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        if (!claims.lock(id, cid)) {
            throw new ClaimNotFoundException(id, claimId);
        }
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        if (List.of("SETTLED", "VOID", "DELETED").contains(current.status())) {
            throw new InvalidClaimException("A " + current.status() + " claim cannot be shared.");
        }
        String with = people.name(id, change.personId())
                .orElseThrow(() -> new InvalidClaimException("The person is not on the sheet."));
        if (change.personId() == current.personId()) {
            throw new InvalidClaimException("A claim cannot be shared with its own person.");
        }
        BigDecimal total = change.share();
        for (ClaimShare s : current.shares()) {
            if (s.personId() == change.personId()) {
                throw new InvalidClaimException(with + " already holds a share of the claim.");
            }
            total = total.add(new BigDecimal(s.share()));
        }
        if (total.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new InvalidClaimException("The claim's shares would add up to more than 100.00.");
        }
        Rollup.Snapshot before = rollup.take(id);
        claims.share(id, cid, change.personId(), change.share());
        ClaimResponse changed = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        String name = people.name(id, changed.personId()).orElse("");
        audit.change("CLAIM_SHARED", id, change.user(), "person=" + name, "amount=" + changed.amount(),
                "date=" + changed.date(), "with=" + with, "share=" + change.share().toPlainString());
        rollup.record(id, change.user(), before);
        claim.set(changed);
    }
}
