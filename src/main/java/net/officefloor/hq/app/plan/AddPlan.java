package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Add a plan to a person on the sheet. A bad amount or interval, or an end before the start, is refused and writes nothing. */
public class AddPlan {
    /** At most this many days between plan dates. */
    private static final int MAX_EVERY = 36600;

    public void add(@PathVariable("sheetId") String sheetId, @RequestBody PlanRequest request, SheetRepository sheets,
            SettingRepository settings, ClaimRepository claims, PlanRepository plans, Audit audit,
            ObjectResponse<List<PlanResponse>> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        Long personId = request.personId();
        String personName = personId == null ? null : claims.personName(id, personId);
        if (personName == null) throw new InvalidSheetException("No such person.");
        BigDecimal amount = amount(request.amount());
        LocalDate start = date(request.start(), "start", today);
        String rawDay = request.day() == null ? "" : request.day().trim();
        Integer day = rawDay.isEmpty() ? null : day(rawDay);
        int every = day == null ? every(request.every()) : 0;
        String rawEnd = request.end() == null ? "" : request.end().trim();
        if (rawEnd.isEmpty()) throw new InvalidSheetException("Enter the end date.");
        LocalDate end = date(rawEnd, "end", today);
        if (end.isBefore(start)) throw new InvalidSheetException("The end date must be on or after the start date.");
        String rawSheet = request.sheet() == null ? "" : request.sheet().trim();
        String target = null;
        if (!rawSheet.isEmpty()) {
            if (!settings.descendants(id).contains(rawSheet))
                throw new InvalidSheetException("The sheet " + rawSheet + " is not a descendant of this sheet.");
            target = rawSheet;
        }
        plans.add(id, personId, amount, start, every, day, end, target);
        audit.record("PLAN_ADDED sheet=" + id + " by=" + by + " name=" + personName + " amount=" + amount.toPlainString()
                + " start=" + start + (day == null ? " every=" + every : " day=" + day) + " end=" + end
                + (target == null ? "" : " sheet=" + target));
        response.send(plans.list(id));
    }

    private static BigDecimal amount(String raw) throws InvalidSheetException {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) throw new InvalidSheetException("Enter an amount.");
        if (!text.matches("\\d{1,12}(\\.\\d{1,2})?"))
            throw new InvalidSheetException("Enter an amount of 0.00 or more with at most two decimals.");
        return new BigDecimal(text).setScale(2);
    }

    private static int day(String text) throws InvalidSheetException {
        if (!text.matches("\\d{1,2}")) throw new InvalidSheetException("Enter the day of the month as a whole number from 1 to 31.");
        int n = Integer.parseInt(text);
        if (n < 1 || n > 31) throw new InvalidSheetException("The day of the month must be from 1 to 31.");
        return n;
    }

    private static int every(String raw) throws InvalidSheetException {
        String text = raw == null ? "" : raw.trim();
        if (!text.matches("\\d{1,6}")) throw new InvalidSheetException("Enter every how many days as a whole number.");
        int n = Integer.parseInt(text);
        if (n < 1) throw new InvalidSheetException("Every must be at least 1 day.");
        if (n > MAX_EVERY) throw new InvalidSheetException("Every must be at most " + MAX_EVERY + " days.");
        return n;
    }

    private static LocalDate date(String raw, String which, LocalDate today) throws InvalidSheetException {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) return today;
        if (!text.matches("\\d{4}-\\d{2}-\\d{2}")) throw new InvalidSheetException("Enter the " + which + " date as yyyy-mm-dd.");
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter a real " + which + " date.");
        }
    }
}
