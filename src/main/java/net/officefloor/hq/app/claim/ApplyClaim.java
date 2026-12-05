package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the claim's new amount, date (blank = the sheet's today), note, the number it corrects its reference and its tags, and records the signed-in user as its last editor (its due-by stays as fixed when it was created); the claim as it now is goes on. */
public class ApplyClaim {
    public Claim apply(@Val ValidClaim request, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            HttpServletRequest http) {
        Claim updated = new Claim(claim.id(), claim.sheetId(), claim.personId(), request.amountCents(),
                request.dateOr(sheet.todayDate()), request.note(), claim.status(), claim.number(), claim.settledDueCents(),
                claim.openedBy(), claim.stated(), claim.statedDueCents(), request.corrects(),
                claim.dueBy(), claim.deferredUntil(), claim.proofs(), claim.splitFrom(), claim.lateEntry(), claim.remindedOn(), request.ref(), request.tags(), claim.mark());
        repository.update(updated);
        repository.setEditedBy(claim.id(), AuditLine.user(http));
        return updated;
    }
}
