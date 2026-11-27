package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Add a plan to a person: an amount (above zero, at most two decimals), a start date (blank = the sheet's today),
 * every N days (a whole number, at least 1) or a day of the month (1 to 31, not both) and an end date (on or after the start), and optionally one of the sheet's descendants
 * (a sheet id) whose person of the same name the claims are generated for. Anything else is refused and
 * nothing changes. Audited as PLAN_ADDED.
 */
public class AddPlan {
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,12}(\\.\\d{1,2})?");

    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody PlanRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long pid = Claims.id(personId, "No such person on this sheet.");
        String amountText = request == null || request.amount() == null ? "" : request.amount().trim();
        if (amountText.isEmpty()) {
            throw new InvalidSheetException("An amount is required.");
        }
        if (!AMOUNT.matcher(amountText).matches()) {
            throw new InvalidSheetException("The amount must be a number above zero with at most two decimals.");
        }
        BigDecimal amount = new BigDecimal(amountText).setScale(2);
        if (amount.signum() <= 0) {
            throw new InvalidSheetException("The amount must be above zero.");
        }
        String everyText = request.every() == null ? "" : request.every().trim();
        String dayText = request.day() == null ? "" : request.day().trim();
        Integer day = null;
        if (!dayText.isEmpty()) {
            if (!everyText.isEmpty()) {
                throw new InvalidSheetException("Give either every N days or a day of the month, not both.");
            }
            day = dayText.matches("\\d{1,2}") ? Integer.parseInt(dayText) : 0;
            if (day < 1 || day > 31) {
                throw new InvalidSheetException("The day of the month must be a whole number from 1 to 31.");
            }
        }
        int every;
        try {
            every = everyText.matches("\\d{1,6}") ? Integer.parseInt(everyText) : 0;
        } catch (NumberFormatException e) {
            every = 0;
        }
        if (day != null) {
            every = 0;
        } else if (every < 1) {
            throw new InvalidSheetException("Every must be a whole number of days, at least 1.");
        }
        store.ensure(id);
        LocalDate start = date(request.start(), store.today(id), "start");
        LocalDate end = date(request.end(), null, "end");
        if (end.isBefore(start)) {
            throw new InvalidSheetException("The end date must be on or after the start date.");
        }
        String target = request.sheet() == null || request.sheet().isBlank() ? null : request.sheet().trim();
        if (target != null && !store.isDescendant(id, target)) {
            throw new InvalidSheetException("Sheet " + target + " is not a descendant of this sheet.");
        }
        if (!store.addPlan(id, pid, amount, start, every, day, end, target)) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        audit.record(AuditLines.line("PLAN_ADDED", id, user, "name=" + store.personName(id, pid),
                "amount=" + amount.toPlainString(), "start=" + start, day != null ? "day=" + day : "every=" + every, "end=" + end) + (target == null ? "" : " sheet=" + target));
        sheet.set(SheetResponse.of(id, store));
    }

    private static LocalDate date(String value, LocalDate blank, String what) throws InvalidSheetException {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            if (blank == null) {
                throw new InvalidSheetException("The " + what + " date is required.");
            }
            return blank;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The " + what + " date must be a date (yyyy-mm-dd).");
        }
    }
}
