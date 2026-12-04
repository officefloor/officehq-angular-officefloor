package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimFields;
import net.officefloor.hq.app.claim.ClaimLockStore;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/plans/{planId}/amount: change a plan's amount from the sheet's today. Claims
 * generated from then on take the new amount; of the claims already generated, those still DRAFT are edited to
 * the new amount as the claim form would edit them (CLAIM_EDITED each, in plan-date order; a draft the claim form
 * would refuse to edit is left as it is), and claims in any other status keep theirs.
 */
public class ChangePlanAmount {
    public void change(@PathVariable("sheetId") String sheetId, @PathVariable("planId") String planId,
            @RequestBody PlanAmountRequest request, PlanStore store, ClaimStore claims, PeriodStore periods,
            PersonStore people, ClaimLockStore locks, Rollup rollup,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<PlanAmountResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String raw = request == null || request.amount() == null ? "" : request.amount().trim();
        if (!ValidatePlan.AMOUNT.matcher(raw).matches() || new BigDecimal(raw).signum() <= 0) {
            throw new InvalidSheetRequestException("Enter a plan amount above zero with up to two decimals.");
        }
        Plan plan = store.find(sheet, PlanStore.id(planId));
        if (plan == null) {
            throw new InvalidSheetRequestException(PlanStore.NO_PLAN);
        }
        BigDecimal amount = new BigDecimal(raw).setScale(2);
        String by = SignedInUser.name(user);
        store.changeAmount(plan.id(), store.today(sheet), amount);
        audit.record("PLAN_CHANGED sheet=" + sheet + " by=" + by + " name="
                + claims.personName(sheet, plan.personId()) + " start=" + plan.start() + " amount="
                + amount.toPlainString());
        // the plan's claims live on the sheet it names (a descendant), else on this one
        String on = plan.sheet() != null ? plan.sheet() : sheet;
        java.util.List<Claim> edited = new java.util.ArrayList<>();
        for (long claimId : store.madeClaimIds(plan.id())) {
            Claim claim = editDraft(on, claimId, amount, by, claims, periods, people, locks, rollup, audit);
            if (claim != null && on.equals(sheet)) {
                edited.add(claim); // a claim edited on a descendant sheet is not one of this sheet's
            }
        }
        response.send(new PlanAmountResult(store.find(sheet, plan.id()), edited));
    }

    /** Edit one generated claim to the amount as the claim form would: the edited claim, null when it is not a draft
     *  (or already has the amount) or the edit is refused. */
    private static Claim editDraft(String sheet, long id, BigDecimal amount, String by, ClaimStore claims,
            PeriodStore periods, PersonStore people, ClaimLockStore locks, Rollup rollup, Audit audit) {
        Claim existing = claims.find(sheet, id);
        if (existing == null || !ClaimStatus.DRAFT.equals(existing.status())
                || new BigDecimal(existing.amount()).compareTo(amount) == 0) {
            return null;
        }
        String holder = locks.holder(sheet, id);
        if (holder != null && !holder.equals(by)) {
            return null;
        }
        LocalDate date = LocalDate.parse(existing.date());
        ClaimFields fields = new ClaimFields(amount, date, existing.note() == null ? "" : existing.note(),
                existing.corrects(), existing.ref(), existing.tags());
        Claim updated;
        Rollup.Snapshot before = rollup.snapshot(sheet);
        try {
            periods.refuseIfClosed(sheet, LocalDate.parse(existing.dueBy()));
            people.refuseIfRetiredBefore(sheet, existing.personId(), date);
            updated = claims.update(sheet, id, fields, by);
        } catch (InvalidSheetRequestException e) {
            return null; // the claim form would refuse this edit: the draft keeps its amount
        }
        if (updated == null) {
            return null;
        }
        locks.release(sheet, id, by);
        audit.record("CLAIM_EDITED sheet=" + sheet + " by=" + by + " person="
                + claims.personName(sheet, updated.personId()) + " amount=" + updated.amount() + " date="
                + updated.date() + (updated.number() != null ? " number=" + updated.number() : ""));
        rollup.report(sheet, by, before);
        return claims.find(sheet, id);
    }
}
