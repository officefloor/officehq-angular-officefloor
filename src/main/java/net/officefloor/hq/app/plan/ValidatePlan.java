package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a plan's fields before anything is written (the end against a defaulted start is checked on save). */
public class ValidatePlan {
    static final Pattern AMOUNT = Pattern.compile("\\d{1,12}(\\.\\d{1,2})?");
    private static final Pattern EVERY = Pattern.compile("\\d{1,9}");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody PlanRequest request, Out<PlanFields> fields) throws InvalidSheetRequestException {
        String amount = request == null || request.amount() == null ? "" : request.amount().trim();
        if (!AMOUNT.matcher(amount).matches() || new BigDecimal(amount).signum() <= 0) {
            throw new InvalidSheetRequestException("Enter a plan amount above zero with up to two decimals.");
        }
        String every = request.every() == null ? "" : request.every().trim();
        String day = request.day() == null ? "" : request.day().trim();
        Integer everyDays = null;
        Integer monthDay = null;
        if (!day.isEmpty()) {
            if (!every.isEmpty()) {
                throw new InvalidSheetRequestException("Enter either every how many days or a day of the month, not both.");
            }
            if (!EVERY.matcher(day).matches() || Integer.parseInt(day) < 1 || Integer.parseInt(day) > 31) {
                throw new InvalidSheetRequestException("Enter the day of the month as a whole number from 1 to 31.");
            }
            monthDay = Integer.parseInt(day);
        } else {
            if (!EVERY.matcher(every).matches() || Integer.parseInt(every) < 1) {
                throw new InvalidSheetRequestException("Enter every how many days as a whole number of at least 1.");
            }
            everyDays = Integer.parseInt(every);
        }
        LocalDate start = date(request.start(), false, "Enter a start date as yyyy-mm-dd.");
        LocalDate end = date(request.end(), true, "Enter an end date as yyyy-mm-dd.");
        if (start != null && end.isBefore(start)) {
            throw new InvalidSheetRequestException("The end date cannot be before the start date.");
        }
        fields.set(new PlanFields(new BigDecimal(amount).setScale(2), start, everyDays, monthDay, end,
                request.sheet() == null || request.sheet().isBlank() ? null : request.sheet().trim()));
    }

    private static LocalDate date(String raw, boolean required, String message) throws InvalidSheetRequestException {
        String t = raw == null ? "" : raw.trim();
        if (t.isEmpty() && !required) {
            return null;
        }
        try {
            return LocalDate.parse(t, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetRequestException(message);
        }
    }
}
