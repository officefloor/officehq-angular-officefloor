package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Share a claim with another person on the sheet and write CLAIM_SHARED ... with=<person> share=<share>. Refused,
 * changing nothing: a SETTLED, VOID or DELETED claim, the claim's own person, a person already holding a share of it,
 * or shares that would total more than 100.00.
 */
public class ApplyClaimShare {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimShareChange change,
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
        ClaimStatus status = before.status();
        if (status == ClaimStatus.SETTLED || status == ClaimStatus.VOID || status == ClaimStatus.DELETED) {
            throw new InvalidClaimException("A " + status + " claim cannot be shared");
        }
        Person holder = people.find(sheetId, change.personId())
                .orElseThrow(() -> new InvalidClaimException("Choose a person on this sheet to share the claim with"));
        if (holder.id() == before.personId()) {
            throw new InvalidClaimException("A claim cannot be shared with its own person");
        }
        BigDecimal total = change.share();
        for (ClaimShare s : before.shares()) {
            if (s.personId() == holder.id()) {
                throw new InvalidClaimException(holder.name() + " already holds a share of the claim");
            }
            total = total.add(s.share());
        }
        if (total.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new InvalidClaimException("The claim's shares cannot total more than 100.00");
        }
        Rollup.Snapshot figures = rollup.snapshot(sheetId);
        claims.share(id, holder.id(), change.share());
        Claim claim = claims.find(sheetId, id).orElseThrow();
        audit.record(ClaimAudit.line("CLAIM_SHARED", change.user(),
                people.find(sheetId, claim.personId()).orElseThrow(), claim)
                + " with=" + holder.name() + " share=" + change.share().setScale(2).toPlainString());
        rollup.record(sheetId, change.user(), figures);
        claimOut.set(claim);
    }
}
