package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the plan's values and check them before anything is loaded or written: an amount as the claim
 *  form takes it (up to two decimals, not negative), real dates, every a whole number of days at least 1
 *  or (for a monthly plan, instead) a day of the month from 1 to 31,
 *  and an end not before the start (checked against the sheet's today later when the start is blank). */
public class ValidatePlan {

    private static final Pattern AMOUNT = Pattern.compile("\\d+(\\.\\d{1,2})?");

    private static final Pattern EVERY = Pattern.compile("\\d{1,9}");

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody PlanRequest request, Out<PlanInput> body) throws InvalidPlanException {
        String amount = request == null || request.amount() == null ? "" : request.amount().trim();
        if (amount.isEmpty()) {
            throw new InvalidPlanException("Give the plan an amount.");
        }
        if (!AMOUNT.matcher(amount).matches()) {
            throw new InvalidPlanException("The amount must be a number, not negative, with up to two decimals.");
        }
        LocalDate start = date(request.start(), "start");
        String every = request.every() == null ? "" : request.every().trim();
        String dayText = request.day() == null ? "" : request.day().trim();
        Integer day = null;
        if (!dayText.isEmpty()) {
            if (!every.isEmpty()) {
                throw new InvalidPlanException("Give the plan either every (days) or a day of the month, not both.");
            }
            if (!EVERY.matcher(dayText).matches() || Integer.parseInt(dayText) < 1
                    || Integer.parseInt(dayText) > 31) {
                throw new InvalidPlanException("The day of the month must be a whole number from 1 to 31.");
            }
            day = Integer.parseInt(dayText);
        } else if (!EVERY.matcher(every).matches() || Integer.parseInt(every) < 1) {
            throw new InvalidPlanException("Every must be a whole number of days, at least 1.");
        }
        LocalDate end = date(request.end(), "end");
        if (end == null) {
            throw new InvalidPlanException("Give the plan an end date.");
        }
        if (start != null && end.isBefore(start)) {
            throw new InvalidPlanException("The end date must be on or after the start date.");
        }
        String target = request.sheet() == null || request.sheet().trim().isEmpty() ? null : request.sheet().trim();
        body.set(new PlanInput(new BigDecimal(amount).setScale(2), start, day != null ? 0 : Integer.parseInt(every), day, end,
                target));
    }

    private static LocalDate date(String text, String what) throws InvalidPlanException {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(t, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidPlanException("The " + what + " date must be a real date (yyyy-mm-dd).");
        }
    }
}
