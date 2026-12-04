package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/plans/{planId}/amount: change a plan's amount from the sheet's today. Claims
 * generated from then on take the new amount; claims already generated keep theirs.
 */
public class ChangePlanAmount {
    public void change(@PathVariable("sheetId") String sheetId, @PathVariable("planId") String planId,
            @RequestBody PlanAmountRequest request, PlanStore store, ClaimStore claims,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Plan> response) throws InvalidSheetRequestException {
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
        store.changeAmount(plan.id(), store.today(sheet), amount);
        audit.record("PLAN_CHANGED sheet=" + sheet + " by=" + SignedInUser.name(user) + " name="
                + claims.personName(sheet, plan.personId()) + " start=" + plan.start() + " amount="
                + amount.toPlainString());
        response.send(store.find(sheet, plan.id()));
    }
}
