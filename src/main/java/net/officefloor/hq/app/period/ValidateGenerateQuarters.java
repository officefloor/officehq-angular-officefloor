package net.officefloor.hq.app.period;

import java.time.YearMonth;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a generate of a calendar year's quarterly periods before anything is written: a signed-in user, a
 * loaded sheet and a year as yyyy. Publishes the year's months (January to December) to generate quarters of.
 */
public class ValidateGenerateQuarters {

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody QuarterGenerateRequest request,
            SettingRepository settings, PeriodRepository repository, Out<ValidGenerate> generate)
            throws InvalidPeriodException {
        ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(), InvalidPeriodException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String year = request == null || request.year() == null ? "" : request.year().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPeriodException("Sign in first.");
        }
        if (id.isEmpty() || !repository.lockSheet(id)) {
            throw new InvalidPeriodException("Load the sheet first.");
        }
        if (!year.matches("\\d{4}") || Integer.parseInt(year) < 1) {
            throw new InvalidPeriodException("Enter a year as yyyy.");
        }
        int y = Integer.parseInt(year);
        generate.set(new ValidGenerate(by, id, YearMonth.of(y, 1), YearMonth.of(y, 12)));
    }
}
