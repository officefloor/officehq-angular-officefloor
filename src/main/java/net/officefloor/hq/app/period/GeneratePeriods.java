package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/periods/generate: make one period per calendar month from the
 * from-date's month to the to-date's month, named yyyy-mm, leaving out a month whose name is
 * already a period or whose days overlap one; each made is written as PERIOD_ADDED.
 */
public class GeneratePeriods {
    public void generate(@PathVariable("sheetId") String sheetId, @RequestBody PeriodGenerateRequest request,
            SheetStore sheets, PeriodStore store, Audit audit, SettingsStore roles,
            ObjectResponse<GeneratedPeriods> response) throws InvalidPeriodException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPeriodException("Sign in first.");
        String sheet = sheetId == null ? "" : sheetId.trim();
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPeriodException("Load the sheet first.");
        if (roles.viewer(sheet, user)) throw new InvalidPeriodException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPeriodException(Role.ARCHIVED_REFUSED);
        LocalDate from = date(request.from(), "from", today);
        LocalDate to = date(request.to(), "to", from);
        if (to.isBefore(from)) throw new InvalidPeriodException("The to-date must be on or after the from-date.");
        if (YearMonth.from(from).plusMonths(1200).isBefore(YearMonth.from(to)))
            throw new InvalidPeriodException("Generate at most 1200 months at once.");
        List<Period> made = store.generateMonths(sheet, YearMonth.from(from), YearMonth.from(to), user);
        for (Period p : made)
            audit.change("PERIOD_ADDED", sheet, user, "period=" + p.name(), "from=" + p.from(), "to=" + p.to());
        response.send(new GeneratedPeriods(made.size(), made));
    }

    private static LocalDate date(String text, String which, LocalDate blank) throws InvalidPeriodException {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) return blank;
        try {
            return LocalDate.parse(t);
        } catch (DateTimeParseException e) {
            throw new InvalidPeriodException("Enter a " + which + "-date as yyyy-mm-dd.");
        }
    }
}
