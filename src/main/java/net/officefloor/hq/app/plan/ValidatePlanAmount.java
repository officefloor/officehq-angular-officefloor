package net.officefloor.hq.app.plan;

import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads a plan's new amount from the body; refuses one that is not a number with up to two decimals (not negative). */
public class ValidatePlanAmount {
    private static final Pattern AMOUNT = Pattern.compile("(\\d{1,13})(?:\\.(\\d{1,2}))?");

    public void validate(@RequestBody(required = false) PlanAmountRequest request, Out<PlanAmount> body)
            throws InvalidPlanException {
        String amount = request == null || request.amount() == null ? "" : request.amount().trim();
        var m = AMOUNT.matcher(amount);
        if (!m.matches()) {
            throw new InvalidPlanException("The amount must be a number with up to two decimals.");
        }
        String fraction = m.group(2) == null ? "0" : (m.group(2) + "0").substring(0, 2);
        body.set(new PlanAmount(Long.parseLong(m.group(1)) * 100 + Long.parseLong(fraction)));
    }
}
