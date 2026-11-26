package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Reminds an OPEN or PENDING claim of the sheet: records the sheet's today as its reminded date, writes REMIND (a
 * claim line) and publishes the sheet. Refused when the claim is in any other status or was already reminded on the
 * sheet's today. When the sheet has an escalation gap and the previous reminder was at least that many days before the
 * sheet's today, ESCALATE (a claim line) follows the REMIND line, at most once per claim ever.
 */
public class ApplyRemind {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimStatusException {
        String id = SheetIds.valid(sheetId);
        long cid = Ids.parse(claimId);
        ClaimStatus current = cid < 0 ? null : repository.claimStatus(id, cid);
        if (current == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        repository.lockSheet(id);
        StoredClaim claim = repository.claim(id, cid);
        if (!claim.status().live()) {
            throw new InvalidClaimStatusException("A " + claim.status() + " claim cannot be reminded", true);
        }
        LocalDate previous = repository.claimReminded(id, cid);
        if (!repository.remindClaim(id, cid)) {
            throw new InvalidClaimStatusException("This claim was already reminded today", true);
        }
        audit.claimEvent(id, user, "REMIND", claim.person(), claim.amount(), claim.date(), claim.number(), "");
        // escalated when the previous reminder was at least the escalation gap before the sheet's today; once ever
        Integer gap = repository.escalateAfter(id);
        LocalDate today = repository.today(id);
        if (gap != null && previous != null && today != null && !previous.plusDays(gap).isAfter(today)
                && repository.escalateClaim(id, cid)) {
            audit.claimEvent(id, user, "ESCALATE", claim.person(), claim.amount(), claim.date(), claim.number(), "");
        }
        sheet.set(repository.find(id));
    }
}
