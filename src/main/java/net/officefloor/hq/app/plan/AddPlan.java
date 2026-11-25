package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/people/{personId}/plans: add a plan to a person: an amount (up to two
 *  decimals), a start date (blank = the sheet's today), every N days (a whole number, at least 1) or
 *  monthly on a day of the month (1 to 31), and an end date on or after the start, and optionally a descendant sheet (one reached down the
 *  parent links) the claims are made on. Writes PLAN_ADDED; returns the sheet's plans. */
public class AddPlan {

    private static final Pattern AMOUNT = Pattern.compile("\\d{1,10}(\\.\\d{1,2})?");

    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody PlanRequest request, SheetStore sheets, SettingsStore settings, ClaimStore claims,
            PlanStore store, Audit audit, ObjectResponse<List<Plan>> response) throws InvalidPlanException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = trim(request == null ? null : request.user());
        if (user.isEmpty()) throw new InvalidPlanException("Sign in first.");
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPlanException("Load the sheet first.");
        if (settings.viewer(sheet, user)) throw new InvalidPlanException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidPlanException(Role.ARCHIVED_REFUSED);
        long person;
        try {
            person = Long.parseLong(trim(personId));
        } catch (NumberFormatException e) {
            throw new InvalidPlanException("No such person on this sheet.");
        }
        if (!claims.personOnSheet(sheet, person)) throw new InvalidPlanException("No such person on this sheet.");

        String amount = trim(request.amount());
        if (amount.isEmpty()) throw new InvalidPlanException("Enter an amount.");
        if (!AMOUNT.matcher(amount).matches())
            throw new InvalidPlanException("Enter an amount above zero with up to two decimals.");
        String[] parts = amount.split("\\.");
        long cents = Long.parseLong(parts[0]) * 100;
        if (parts.length > 1) cents += Long.parseLong(parts[1].length() == 1 ? parts[1] + "0" : parts[1]);
        if (cents <= 0) throw new InvalidPlanException("Enter an amount above zero with up to two decimals.");

        String startText = trim(request.start());
        LocalDate start = startText.isEmpty() ? today : date(startText, "start");
        String everyText = trim(request.every());
        String dayText = trim(request.day());
        Integer every = null;
        Integer day = null;
        if (!dayText.isEmpty()) {
            if (!everyText.isEmpty())
                throw new InvalidPlanException("Give either every N days or a day of the month, not both.");
            if (!dayText.matches("\\d{1,2}")) throw new InvalidPlanException("The day of the month must be 1 to 31.");
            day = Integer.parseInt(dayText);
            if (day < 1 || day > 31) throw new InvalidPlanException("The day of the month must be 1 to 31.");
        } else {
            if (!everyText.matches("\\d{1,6}"))
                throw new InvalidPlanException("Every must be a whole number of days, at least 1.");
            every = Integer.parseInt(everyText);
            if (every < 1) throw new InvalidPlanException("Every must be a whole number of days, at least 1.");
        }
        String endText = trim(request.end());
        if (endText.isEmpty()) throw new InvalidPlanException("Enter an end date.");
        LocalDate end = date(endText, "end");
        if (end.isBefore(start)) throw new InvalidPlanException("The end date cannot be before the start.");

        String target = trim(request.sheet());
        if (!target.isEmpty() && !store.isDescendant(sheet, target))
            throw new InvalidPlanException("The sheet must be a descendant of this sheet.");

        store.add(sheet, person, cents, start, every, day, end, target.isEmpty() ? null : target, user);
        List<String> fields = new java.util.ArrayList<>(List.of("name=" + claims.personName(sheet, person),
                "amount=" + Claim.money(cents), "start=" + start,
                every != null ? "every=" + every : "day=" + day, "end=" + end));
        if (!target.isEmpty()) fields.add("sheet=" + target);
        audit.change("PLAN_ADDED", sheet, user, fields.toArray(new String[0]));
        response.send(store.list(sheet));
    }

    private static LocalDate date(String text, String what) throws InvalidPlanException {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidPlanException("Enter the " + what + " date as yyyy-mm-dd.");
        }
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
