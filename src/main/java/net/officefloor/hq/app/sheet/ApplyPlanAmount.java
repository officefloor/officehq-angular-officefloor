package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Changes a plan's amount on the sheet's today, records the change, carries the new amount to the claims the plan
 *  made that are still DRAFT (each as the claim form would edit it, writing CLAIM_EDITED) and publishes the sheet. */
public class ApplyPlanAmount {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("planId") String planId,
            @Val ValidPlanAmount amount, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet) throws InvalidSheetIdException, PersonNotFoundException {
        String id = SheetIds.valid(sheetId);
        SheetRepository.StoredPlan plan = repository.storedPlan(id, Ids.parse(planId));
        LocalDate today = repository.today(id);
        if (plan == null || today == null) {
            throw new PersonNotFoundException("No such plan on this sheet");
        }
        repository.lockSheet(id);
        String target = plan.targetSheet() == null ? id : plan.targetSheet();
        if (!target.equals(id)) {
            repository.lockSheet(target);
        }
        Sheet before = repository.find(target);
        repository.changePlanAmount(id, plan.id(), today, amount.amount());
        audit.planChanged(id, user, repository.personName(id, plan.personId()), plan.start(), amount.amount());
        String by = user == null ? "" : user.trim();
        boolean edited = false;
        for (long cid : repository.planClaimIds(id, plan.id())) {
            if (editDraft(target, cid, amount.amount(), by, user, audit, repository)) {
                edited = true;
            }
        }
        if (edited) {
            audit.rollup(target, user, before, repository.find(target));
        }
        sheet.set(repository.find(id));
    }

    /** Sets a generated claim's amount when the claim form would let it be edited: still DRAFT, in an open period,
     *  not being edited by someone else and not totalled from lines. */
    private static boolean editDraft(String sheetId, long cid, BigDecimal amount, String by, String user,
            SheetAudit audit, SheetRepository repository) {
        if (repository.claimStatus(sheetId, cid) != ClaimStatus.DRAFT) {
            return false;
        }
        String lockedBy = repository.claimLockedBy(sheetId, cid);
        if (lockedBy != null && !lockedBy.equalsIgnoreCase(by)) {
            return false;
        }
        if (repository.claimLineTotal(sheetId, cid) != null) {
            return false;
        }
        StoredClaim was = repository.claim(sheetId, cid);
        try {
            repository.checkOpenPeriod(sheetId, was.dueBy());
        } catch (ClosedPeriodException e) {
            return false;
        }
        if (!repository.setDraftAmount(sheetId, cid, amount)) {
            return false;
        }
        repository.setEditedBy(sheetId, cid, by);
        audit.claimEdited(sheetId, user, was.person(), amount, was.date(), was.number());
        return true;
    }
}
