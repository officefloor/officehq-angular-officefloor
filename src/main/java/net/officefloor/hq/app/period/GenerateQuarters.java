package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.util.List;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/periods/generate-quarters: make the four calendar quarters of a year as
 * periods named &lt;yyyy&gt;-Q1 to &lt;yyyy&gt;-Q4, each as the period form would add it, leaving out a
 * quarter whose name is already a period or whose days overlap one; each made is written as
 * PERIOD_ADDED.
 */
public class GenerateQuarters {

    private static final Pattern YEAR = Pattern.compile("\\d{4}");

    public void generate(@PathVariable("sheetId") String sheetId, @RequestBody QuartersGenerateRequest request,
            SheetStore sheets, PeriodStore store, Audit audit, SettingsStore settings,
            ObjectResponse<GeneratedPeriods> response) throws InvalidPeriodException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPeriodException("Sign in first.");
        String sheet = sheetId == null ? "" : sheetId.trim();
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPeriodException("Load the sheet first.");
        if (settings.viewer(sheet, user)) throw new InvalidPeriodException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidPeriodException(Role.ARCHIVED_REFUSED);
        String year = request.year() == null ? "" : request.year().trim();
        if (!YEAR.matcher(year).matches() || Integer.parseInt(year) < 1)
            throw new InvalidPeriodException("Enter a year as yyyy.");
        List<Period> made = store.generateQuarters(sheet, Integer.parseInt(year), user);
        for (Period p : made)
            audit.change("PERIOD_ADDED", sheet, user, "period=" + p.name(), "from=" + p.from(), "to=" + p.to());
        response.send(new GeneratedPeriods(made.size(), made));
    }
}
