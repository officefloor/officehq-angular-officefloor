package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.util.List;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/plans/{planId}/amount: change a plan's amount (above zero, up to two
 *  decimals) on the sheet's today. The new amount applies to the claims generated from then on;
 *  claims already made keep theirs. Writes PLAN_CHANGED; returns the sheet's plans. */
public class ChangePlanAmount {

    private static final Pattern AMOUNT = Pattern.compile("\\d{1,10}(\\.\\d{1,2})?");

    public void change(@PathVariable("sheetId") String sheetId, @PathVariable("planId") String planId,
            @RequestBody PlanAmountRequest request, SheetStore sheets, SettingsStore settings, ClaimStore claims,
            PlanStore store, Audit audit, ObjectResponse<List<Plan>> response) throws InvalidPlanException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPlanException("Sign in first.");
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPlanException("Load the sheet first.");
        if (settings.viewer(sheet, user)) throw new InvalidPlanException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidPlanException(Role.ARCHIVED_REFUSED);
        long id;
        try {
            id = Long.parseLong(planId == null ? "" : planId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPlanException("No such plan on this sheet.");
        }
        Plan plan = store.find(sheet, id);
        if (plan == null) throw new InvalidPlanException("No such plan on this sheet.");

        String amount = request.amount() == null ? "" : request.amount().trim();
        if (amount.isEmpty()) throw new InvalidPlanException("Enter an amount.");
        if (!AMOUNT.matcher(amount).matches())
            throw new InvalidPlanException("Enter an amount above zero with up to two decimals.");
        String[] parts = amount.split("\\.");
        long cents = Long.parseLong(parts[0]) * 100;
        if (parts.length > 1) cents += Long.parseLong(parts[1].length() == 1 ? parts[1] + "0" : parts[1]);
        if (cents <= 0) throw new InvalidPlanException("Enter an amount above zero with up to two decimals.");

        store.changeAmount(id, today, cents, user);
        audit.change("PLAN_CHANGED", sheet, user, "name=" + claims.personName(sheet, plan.personId()),
                "start=" + plan.start(), "amount=" + Claim.money(cents));
        response.send(store.list(sheet));
    }
}
