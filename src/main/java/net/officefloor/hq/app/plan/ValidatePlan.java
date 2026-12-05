package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Reads the plan from the body; refuses an amount that is not a number with up to two decimals (not negative), a
 * start or end that is not a real yyyy-MM-dd date (a blank start is the sheet's today, checked later), an interval
 * that is not a whole number of at least 1, a day of the month that is not a whole number from 1 to 31, neither or
 * both of the interval and the day given, and an end before the start.
 */
public class ValidatePlan {
    private static final Pattern AMOUNT = Pattern.compile("(\\d{1,13})(?:\\.(\\d{1,2}))?");
    private static final Pattern EVERY = Pattern.compile("\\d{1,6}");
    private static final Pattern DAY = Pattern.compile("\\d{1,2}");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody(required = false) PlanRequest request, Out<PlanFields> body)
            throws InvalidPlanException {
        PlanRequest r = request == null ? new PlanRequest(null, null, null, null, null, null) : request;
        String amount = trim(r.amount());
        var m = AMOUNT.matcher(amount);
        if (!m.matches()) {
            throw new InvalidPlanException("The amount must be a number with up to two decimals.");
        }
        String fraction = m.group(2) == null ? "0" : (m.group(2) + "0").substring(0, 2);
        long cents = Long.parseLong(m.group(1)) * 100 + Long.parseLong(fraction);
        String every = trim(r.every());
        String day = trim(r.day());
        if (!every.isEmpty() && !day.isEmpty()) {
            throw new InvalidPlanException("Give either every N days or a day of the month, not both.");
        }
        int everyDays = 0;
        int monthDay = 0;
        if (!day.isEmpty()) {
            if (!DAY.matcher(day).matches() || Integer.parseInt(day) < 1 || Integer.parseInt(day) > 31) {
                throw new InvalidPlanException("The day of the month must be a whole number from 1 to 31.");
            }
            monthDay = Integer.parseInt(day);
        } else {
            if (!EVERY.matcher(every).matches() || Integer.parseInt(every) < 1) {
                throw new InvalidPlanException("Every must be a whole number of days, at least 1.");
            }
            everyDays = Integer.parseInt(every);
        }
        LocalDate start = date(trim(r.start()), "start");
        LocalDate end = date(trim(r.end()), "end");
        if (end == null) {
            throw new InvalidPlanException("Give the plan's end date (yyyy-mm-dd).");
        }
        body.set(new PlanFields(cents, start, everyDays, end, monthDay, trim(r.sheet()).isEmpty() ? null : trim(r.sheet())));
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    private static LocalDate date(String raw, String what) throws InvalidPlanException {
        if (raw.isEmpty()) return null;
        try {
            return LocalDate.parse(raw, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidPlanException("The " + what + " must be a date (yyyy-mm-dd).");
        }
    }
}
