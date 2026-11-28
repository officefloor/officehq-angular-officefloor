package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Change a plan's amount on the sheet's today: claims generated from then on take the new amount, claims
 * already generated keep theirs. A bad amount is refused and writes nothing.
 */
public class ChangePlanAmount {
    public void change(@PathVariable("sheetId") String sheetId, @PathVariable("planId") long planId,
            @RequestBody PlanAmountRequest request, SheetRepository sheets, SettingRepository settings,
            ClaimRepository claims, PlanRepository plans, Audit audit, ObjectResponse<List<PlanResponse>> response)
            throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        plans.lockSheet(id);
        PlanResponse plan = plans.list(id).stream().filter(p -> p.id() == planId).findFirst().orElse(null);
        if (plan == null) throw new InvalidSheetException("No such plan.");
        BigDecimal amount = amount(request.amount());
        String personName = claims.personName(id, plan.personId());
        plans.changeAmount(id, planId, today, amount);
        audit.record("PLAN_CHANGED sheet=" + id + " by=" + by + " name=" + personName + " start=" + plan.start()
                + " amount=" + amount.toPlainString());
        response.send(plans.list(id));
    }

    private static BigDecimal amount(String raw) throws InvalidSheetException {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) throw new InvalidSheetException("Enter an amount.");
        if (!text.matches("\\d{1,12}(\\.\\d{1,2})?"))
            throw new InvalidSheetException("Enter an amount of 0.00 or more with at most two decimals.");
        return new BigDecimal(text).setScale(2);
    }
}
