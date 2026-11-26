package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Validates a plan: the amount by the claim form's rules (no correction), a start and an end date (yyyy-mm-dd; a
 * blank start takes the sheet's today, applied when stored), the end not before the start, and either every N days a
 * whole number of at least 1 or (when a day is given) a day of the month from 1 to 31.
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
        String day = request.day() == null ? "" : request.day().trim();
        Integer everyDays = null;
        Integer monthDay = null;
        if (!day.isEmpty()) {
            if (!every.isEmpty()) {
                throw new InvalidClaimException("Enter either every N days or a day of the month, not both");
            }
            if (!day.matches("\\d{1,2}") || Integer.parseInt(day) < 1 || Integer.parseInt(day) > 31) {
                throw new InvalidClaimException("The day of the month must be a whole number from 1 to 31");
            }
            monthDay = Integer.parseInt(day);
        } else {
            if (!every.matches("\\d{1,6}") || Integer.parseInt(every) < 1) {
                throw new InvalidClaimException("Every must be a whole number of days, at least 1");
            }
            everyDays = Integer.parseInt(every);
        }
        if (start != null && end.isBefore(start)) {
            throw new InvalidClaimException("The end date cannot be before the start date");
        }
        String sheet = request.sheet() == null ? "" : request.sheet().trim();
        plan.set(new ValidPlan(amount.amount(), start, everyDays, monthDay, end, sheet.isEmpty() ? null : sheet));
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
