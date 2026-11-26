package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Sets the due-by of a DRAFT, OPEN or PENDING claim of the sheet directly (a steward only), writes CLAIM_DUE_BY_SET
 * (naming the claim, ending {@code old=<old due-by> new=<new due-by>}) and the moved figures, and publishes the sheet.
 * The set due-by stays as set: a holiday added later does not move it. Overdue, the late charge, grace and the claim's
 * period follow it. Refused when the claim's old or new due-by lies in a closed period.
 */
public class ApplyDueBy {

    private static final Set<ClaimStatus> SETTABLE = Set.of(ClaimStatus.DRAFT, ClaimStatus.OPEN, ClaimStatus.PENDING);

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ValidDueBy dueBy, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimStatusException,
            ClosedPeriodException {
        String id = SheetIds.valid(sheetId);
        long cid = Ids.parse(claimId);
        Long personId = cid < 0 ? null : repository.claimPersonId(id, cid);
        if (personId == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        repository.lockSheet(id);
        String by = user == null ? "" : user.trim();
        if (!"steward".equals(repository.role(id, by))) {
            throw new InvalidClaimStatusException("Only a steward may set a claim's due-by", true);
        }
        StoredClaim claim = repository.claim(id, cid);
        if (!SETTABLE.contains(claim.status())) {
            throw new InvalidClaimStatusException("A " + claim.status() + " claim's due-by cannot be set", true);
        }
        LocalDate date = dueBy.dueBy();
        repository.checkOpenPeriod(id, claim.dueBy());
        repository.checkOpenPeriod(id, date);
        Sheet before = repository.find(id);
        if (!repository.setClaimDueBy(id, cid, date, SETTABLE)) {
            throw new InvalidClaimStatusException("The claim's due-by could not be set", true);
        }
        audit.claimEvent(id, user, "CLAIM_DUE_BY_SET", claim.person(), claim.amount(), claim.date(), claim.number(),
                " old=" + claim.dueBy() + " new=" + date);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
