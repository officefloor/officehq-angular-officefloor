package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a plan to add before anything is written: not a viewer nor an archived sheet, a signed-in
 * user, a loaded sheet, an amount of zero or more with at most two decimals, a start date (blank for
 * the sheet's today), an interval of a whole number of days of at least 1 or (instead) a day of the month from 1 to 31, an end date not before the start, and
 * (when given) a sheet that is one of this sheet's descendants.
 */
public class ValidatePlan {

    private static final Pattern AMOUNT = Pattern.compile("\\d{1,13}(\\.\\d{1,2})?");
    private static final Pattern EVERY = Pattern.compile("\\d{1,9}");
    private static final Pattern DAY = Pattern.compile("\\d{1,2}");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PlanRequest request,
            SettingRepository settings, PlanRepository repository, Out<ValidPlan> body) throws InvalidPlanException {
        ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(), InvalidPlanException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String amount = request == null || request.amount() == null ? "" : request.amount().trim();
        String start = request == null || request.start() == null ? "" : request.start().trim();
        String every = request == null || request.every() == null ? "" : request.every().trim();
        String day = request == null || request.day() == null ? "" : request.day().trim();
        String sheet = request == null || request.sheet() == null ? "" : request.sheet().trim();
        String end = request == null || request.end() == null ? "" : request.end().trim();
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
        LocalDate from = start.isEmpty() ? repository.today(id) : date(start, "Enter the start date as yyyy-mm-dd.");
        if (!every.isEmpty() && !day.isEmpty()) {
            throw new InvalidPlanException("Enter either every how many days or a day of the month, not both.");
        }
        if (every.isEmpty() && day.isEmpty()) {
            throw new InvalidPlanException("Enter how many days apart the claims are, or a day of the month.");
        }
        if (!every.isEmpty() && (!EVERY.matcher(every).matches() || Integer.parseInt(every) < 1)) {
            throw new InvalidPlanException("Enter every how many days as a whole number of at least 1.");
        }
        if (!day.isEmpty() && (!DAY.matcher(day).matches() || Integer.parseInt(day) < 1 || Integer.parseInt(day) > 31)) {
            throw new InvalidPlanException("Enter the day of the month as a whole number from 1 to 31.");
        }
        if (end.isEmpty()) {
            throw new InvalidPlanException("Enter an end date.");
        }
        LocalDate to = date(end, "Enter the end date as yyyy-mm-dd.");
        if (to.isBefore(from)) {
            throw new InvalidPlanException("The end date cannot be before the start date.");
        }
        if (!sheet.isEmpty() && (sheet.equals(id) || !repository.sheetExists(sheet)
                || !SettingRepository.ancestorsOf(repository.jdbc(), sheet, Integer.MAX_VALUE).contains(id))) {
            throw new InvalidPlanException("The sheet must be one of this sheet's descendants.");
        }
        body.set(new ValidPlan(id, by, new BigDecimal(amount).setScale(2), from, every.isEmpty() ? null : Integer.parseInt(every),
                day.isEmpty() ? null : Integer.parseInt(day), to, sheet.isEmpty() ? null : sheet));
    }

    private static LocalDate date(String text, String refusal) throws InvalidPlanException {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidPlanException(refusal);
        }
    }
}
