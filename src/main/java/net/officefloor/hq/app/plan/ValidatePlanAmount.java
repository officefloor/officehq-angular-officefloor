package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a change of a plan's amount (0.00 or more, at most two decimals) by someone who may change the sheet. */
public class ValidatePlanAmount {
    private static final Pattern AMOUNT = Pattern.compile("^(\\d{1,12}(\\.\\d{0,2})?|\\.\\d{1,2})$");

    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("planId") String planId,
            @RequestBody PlanAmountRequest request, SettingsRepository settings, SheetRepository sheets,
            Out<PlanAmountChange> out) throws InvalidPlanException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidPlanException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidPlanException("Sign in first");
        }
        if (settings.isViewer(id, request.user())) {
            throw new InvalidPlanException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(id)) {
            throw new InvalidPlanException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String amount = request.amount() == null ? "" : request.amount().trim();
        if (amount.isEmpty()) {
            throw new InvalidPlanException("An amount is required");
        }
        if (!AMOUNT.matcher(amount).matches()) {
            throw new InvalidPlanException("The amount must be a number of 0 or more with at most two decimals");
        }
        long plan;
        try {
            plan = Long.parseLong(planId == null ? "" : planId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPlanException("No such plan");
        }
        out.set(new PlanAmountChange(id, request.user().trim(), plan, new BigDecimal(amount).setScale(2)));
    }
}
