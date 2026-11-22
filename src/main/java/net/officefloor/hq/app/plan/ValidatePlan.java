package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Bind and validate a plan on a sheet that exists: an amount (0.00 or more, at most two decimals), a start date (blank:
 * the sheet's today), every N days (a whole number, at least 1) or
 * monthly on a day of the month (1 to 31), an end date not before the start, and optionally
 * a sheet that is one of this sheet's descendants to make its claims on.
 */
public class ValidatePlan {
    private static final Pattern AMOUNT = Pattern.compile("^(\\d{1,12}(\\.\\d{0,2})?|\\.\\d{1,2})$");
    private static final Pattern EVERY = Pattern.compile("^\\d{1,5}$");
    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PlanRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<PlanChange> out) throws InvalidPlanException {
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
        String every = request.every() == null ? "" : request.every().trim();
        String dayRaw = request.day() == null ? "" : request.day().trim();
        Integer everyDays = null;
        Integer day = null;
        if (!dayRaw.isEmpty()) {
            if (!every.isEmpty()) {
                throw new InvalidPlanException("Give either every N days or a day of the month, not both");
            }
            if (!EVERY.matcher(dayRaw).matches() || Integer.parseInt(dayRaw) < 1 || Integer.parseInt(dayRaw) > 31) {
                throw new InvalidPlanException("The day of the month must be a whole number from 1 to 31");
            }
            day = Integer.parseInt(dayRaw);
        } else {
            if (!EVERY.matcher(every).matches() || Integer.parseInt(every) < 1) {
                throw new InvalidPlanException("Every must be a whole number of days, at least 1");
            }
            everyDays = Integer.parseInt(every);
        }
        LocalDate start = date(request.start(), "start");
        LocalDate end = date(request.end(), "end");
        if (end == null) {
            throw new InvalidPlanException("An end date is required");
        }
        LocalDate from = start != null ? start : sheets.find(id).orElseThrow().today();
        if (end.isBefore(from)) {
            throw new InvalidPlanException("The end date cannot be before the start date");
        }
        String target = request.sheet() == null ? "" : request.sheet().trim();
        if (target.isEmpty()) {
            target = null;
        } else if (!descendants(id, settings).contains(target) || sheets.find(target).isEmpty()) {
            throw new InvalidPlanException("The sheet must be one of this sheet's descendants");
        }
        out.set(new PlanChange(id, request.user().trim(), new BigDecimal(amount).setScale(2), from, everyDays, day, end, target));
    }

    /** The sheets below this one (children naming it as parent, and theirs); never the sheet itself. */
    static java.util.Set<String> descendants(String root, SettingsRepository settings) {
        java.util.Set<String> found = new java.util.HashSet<>();
        java.util.Deque<String> queue = new java.util.ArrayDeque<>(settings.children(root));
        while (!queue.isEmpty()) {
            String next = queue.poll();
            if (!next.equals(root) && found.add(next)) {
                queue.addAll(settings.children(next));
            }
        }
        return found;
    }

    private static LocalDate date(String raw, String what) throws InvalidPlanException {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) {
            return null;
        }
        if (!DATE.matcher(s).matches()) {
            throw new InvalidPlanException("The " + what + " date must be yyyy-mm-dd");
        }
        try {
            return LocalDate.parse(s);
        } catch (DateTimeParseException e) {
            throw new InvalidPlanException("The " + what + " date must be yyyy-mm-dd");
        }
    }
}
