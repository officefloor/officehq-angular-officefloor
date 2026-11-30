package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a change of a plan's amount before anything is written: not a viewer nor an archived sheet, a
 * signed-in user, a loaded sheet, a plan on it, and an amount of zero or more with at most two decimals.
 */
public class ValidatePlanAmount {

    private static final Pattern AMOUNT = Pattern.compile("\\d{1,13}(\\.\\d{1,2})?");

    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("planId") String planId,
            @RequestBody PlanAmountRequest request, SettingRepository settings, PlanRepository repository,
            PersonRepository people, Out<ValidPlanAmount> body) throws InvalidPlanException {
        ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(), InvalidPlanException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String amount = request == null || request.amount() == null ? "" : request.amount().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPlanException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPlanException("Load the sheet first.");
        }
        if (amount.isEmpty()) {
            throw new InvalidPlanException("Enter an amount.");
        }
        if (!AMOUNT.matcher(amount).matches()) {
            throw new InvalidPlanException("Enter an amount of zero or more with at most two decimals.");
        }
        repository.lockSheet(id);
        Plan plan;
        try {
            plan = repository.find(id, Long.parseLong(planId == null ? "" : planId.trim()));
        } catch (NumberFormatException e) {
            plan = null;
        }
        if (plan == null) {
            throw new InvalidPlanException("That plan is not on this sheet.");
        }
        var person = people.find(id, plan.personId());
        if (person.isEmpty()) {
            throw new InvalidPlanException("That plan is not on this sheet.");
        }
        body.set(new ValidPlanAmount(id, by, new BigDecimal(amount).setScale(2), plan, person.get().name()));
    }
}
