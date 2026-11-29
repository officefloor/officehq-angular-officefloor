package net.officefloor.hq.app.period;

import java.time.YearMonth;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a generate of a fiscal year's monthly periods before anything is written: a signed-in user, a
 * loaded sheet and a year as yyyy. Fiscal year FY<yyyy> starts on the first day of the sheet's fiscal start
 * month in that calendar year and runs twelve months. Publishes the months to generate.
 */
public class ValidateGenerateFy {

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody FyGenerateRequest request,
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
            throw new InvalidPeriodException("Enter a fiscal year as yyyy.");
        }
        YearMonth first = YearMonth.of(Integer.parseInt(year), settings.fiscalStartMonth(id));
        generate.set(new ValidGenerate(by, id, first, first.plusMonths(11)));
    }
}
