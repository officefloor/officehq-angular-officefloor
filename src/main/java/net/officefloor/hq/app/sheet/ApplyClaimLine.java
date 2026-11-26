package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Adds the validated line to a DRAFT claim of the sheet — an edit of the claim: its amount becomes the quantities
 * times the unit amounts of its lines added up — writes CLAIM_LINE_ADDED (the claim with its new amount, ending
 * {@code label=<label> qty=<qty> unit=<unit>}) and publishes the sheet. Refused when the claim is not a DRAFT, lies
 * in a closed period or is locked by another user's open editor.
 */
public class ApplyClaimLine {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ValidClaimLine line, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimStatusException,
            ClosedPeriodException, InvalidClaimException {
        String id = SheetIds.valid(sheetId);
        long cid = Ids.parse(claimId);
        ClaimStatus current = cid < 0 ? null : repository.claimStatus(id, cid);
        if (current == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        repository.lockSheet(id);
        Sheet before = repository.find(id);
        StoredClaim claim = repository.claim(id, cid);
        if (claim.status() != ClaimStatus.DRAFT) {
            throw new InvalidClaimStatusException("A line can only be added to a DRAFT claim", true);
        }
        String by = user == null ? "" : user.trim();
        String lockedBy = repository.claimLockedBy(id, cid);
        if (lockedBy != null && !lockedBy.equalsIgnoreCase(by)) {
            throw new InvalidClaimStatusException("This claim is being edited by " + lockedBy, true);
        }
        repository.checkOpenPeriod(id, claim.dueBy());
        BigDecimal total = repository.addClaimLine(id, cid, line.label(), line.qty(), line.unit());
        if (total == null) {
            throw new InvalidClaimException("The lines add up to too large an amount");
        }
        repository.setEditedBy(id, cid, by);
        audit.claimEvent(id, user, "CLAIM_LINE_ADDED", claim.person(), total, claim.date(), claim.number(),
                " label=" + line.label() + " qty=" + line.qty() + " unit=" + line.unit().toPlainString());
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
