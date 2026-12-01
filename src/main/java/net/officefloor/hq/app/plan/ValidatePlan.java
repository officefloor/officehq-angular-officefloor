package net.officefloor.hq.app.plan;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.hq.app.claim.ClaimAmount;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a plan's shape: the amount by the claim form's rule, every a whole number of at least 1, the dates. */
public class ValidatePlan {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid PlanRequest request, Out<ValidPlan> body)
            throws InvalidPlanException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        BigDecimal amount;
        try {
            amount = ClaimAmount.parse(request.amount());
        } catch (InvalidClaimException e) {
            throw new InvalidPlanException(e.getMessage());
        }
        String everyText = request.every() == null ? "" : request.every().trim();
        if (!everyText.matches("\\d{1,6}") || Integer.parseInt(everyText) < 1) {
            throw new InvalidPlanException("Every must be a whole number of days, at least 1.");
        }
        LocalDate start = date(request.start(), "start");
        LocalDate end = date(request.end(), "end");
        if (end == null) {
            throw new InvalidPlanException("A plan needs an end date.");
        }
        body.set(new ValidPlan(request.user().trim(), amount, start, Integer.parseInt(everyText), end));
    }

    private static LocalDate date(String value, String which) throws InvalidPlanException {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidPlanException("The plan's " + which + " must be a date (yyyy-mm-dd).");
        }
    }
}
