package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Validates a plan: the amount by the claim form's rules (no correction), a start and an end date (yyyy-mm-dd; a
 * blank start takes the sheet's today, applied when stored), the end not before the start, and every N days a whole
 * number of at least 1.
 */
public class ValidatePlan {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody PlanRequest request, Out<ValidPlan> plan) throws InvalidClaimException {
        if (request == null) {
            throw new InvalidClaimException("Enter an amount");
        }
        ValidClaim amount = ClaimRules.check(request.amount(), null, null, null);
        LocalDate start = date(request.start(), "Enter a start date as yyyy-mm-dd");
        LocalDate end = date(request.end(), "Enter an end date as yyyy-mm-dd");
        if (end == null) {
            throw new InvalidClaimException("Enter an end date as yyyy-mm-dd");
        }
        String every = request.every() == null ? "" : request.every().trim();
        if (!every.matches("\\d{1,6}") || Integer.parseInt(every) < 1) {
            throw new InvalidClaimException("Every must be a whole number of days, at least 1");
        }
        if (start != null && end.isBefore(start)) {
            throw new InvalidClaimException("The end date cannot be before the start date");
        }
        plan.set(new ValidPlan(amount.amount(), start, Integer.parseInt(every), end));
    }

    private static LocalDate date(String raw, String error) throws InvalidClaimException {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(s, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException(error);
        }
    }
}
