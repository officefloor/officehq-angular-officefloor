package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.web.HttpHeaderParameter;

/** Stores (on a DRAFT claim only) the validated amount, date (blank: the sheet's today) and note on a claim of the sheet and publishes the sheet. */
public class ApplyClaim {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ValidClaim claim, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, ClosedPeriodException,
            InvalidClaimStatusException, InvalidClaimException {
        String id = SheetIds.valid(sheetId);
        Sheet before = repository.find(id);
        long cid = Ids.parse(claimId);
        LocalDate today = repository.today(id);
        LocalDate date = claim.date() == null ? today : claim.date();
        ClaimStatus current = cid < 0 ? null : repository.claimStatus(id, cid);
        if (current != null && current != ClaimStatus.DRAFT) {
            throw new InvalidClaimStatusException("Only a DRAFT claim can be edited; void it and add a new one", true);
        }
        String lockedBy = cid < 0 ? null : repository.claimLockedBy(id, cid);
        if (lockedBy != null && !lockedBy.equalsIgnoreCase(user == null ? "" : user.trim())) {
            throw new InvalidClaimStatusException("This claim is being edited by " + lockedBy, true);
        }
        if (today != null && current != null) {
            // an edit leaves the due-by as it was fixed, so the claim's period stays the one containing it
            repository.checkOpenPeriod(id, repository.claim(id, cid).dueBy());
            repository.checkNotRetired(id, repository.claimPersonId(id, cid), date);
            repository.checkCorrects(id, repository.claimPersonId(id, cid), claim.corrects());
            repository.checkCorrectionLimit(id, repository.claimPersonId(id, cid), claim.corrects(), claim.amount(), cid);
        }
        BigDecimal lineTotal = current == null ? null : repository.claimLineTotal(id, cid);
        if (lineTotal != null && lineTotal.compareTo(claim.amount()) != 0) {
            throw new InvalidClaimException("This claim's amount is the total of its lines (" + lineTotal
                    + "); it cannot be typed");
        }
        if (current != null) {
            repository.checkRef(id, claim.ref(), cid);
        }
        if (today == null || cid < 0 || !repository.updateClaim(id, cid, claim.amount(), date, claim.note(), claim.corrects(),
                claim.ref())) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        repository.setClaimTags(id, cid, claim.tags());
        repository.unlockClaim(id, cid, user == null ? "" : user.trim());
        repository.setEditedBy(id, cid, user == null ? "" : user.trim());
        audit.claimEdited(id, user, repository.claimPersonName(id, cid), claim.amount(), date,
                repository.claim(id, cid).number());
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
