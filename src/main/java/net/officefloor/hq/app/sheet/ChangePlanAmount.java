package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Change a plan's amount (above zero, at most two decimals) from the sheet's today: the claims it generates from
 * then on take the new amount; claims already generated keep theirs. The change is kept on the plan's list of
 * changes. Anything else is refused and nothing changes. Audited as PLAN_CHANGED.
 */
public class ChangePlanAmount {
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,12}(\\.\\d{1,2})?");

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("planId") String planId,
            @RequestBody PlanAmountRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        long plid = Claims.id(planId, "No such plan on this sheet.");
        String amountText = request == null || request.amount() == null ? "" : request.amount().trim();
        if (amountText.isEmpty()) {
            throw new InvalidSheetException("An amount is required.");
        }
        if (!AMOUNT.matcher(amountText).matches()) {
            throw new InvalidSheetException("The amount must be a number above zero with at most two decimals.");
        }
        BigDecimal amount = new BigDecimal(amountText).setScale(2);
        if (amount.signum() <= 0) {
            throw new InvalidSheetException("The amount must be above zero.");
        }
        store.ensure(id);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        synchronized (store) {
            SheetStore.Plan plan = store.plans(id).stream().filter(p -> p.id() == plid).findFirst()
                    .orElseThrow(() -> new InvalidSheetException("No such plan on this sheet."));
            store.changePlanAmount(id, plid, amount, store.today(id));
            audit.record(AuditLines.line("PLAN_CHANGED", id, user, "name=" + store.personName(id, plan.personId()),
                    "start=" + plan.start(), "amount=" + amount.toPlainString()));
            sheet.set(SheetResponse.of(id, store));
        }
    }
}
