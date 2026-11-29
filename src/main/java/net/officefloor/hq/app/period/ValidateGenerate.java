package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a generate of monthly periods before anything is written: a signed-in user, a loaded sheet, a
 * from-date (blank for the sheet's today) and a to-date as yyyy-mm-dd with the from on or before the to.
 * Publishes the months to generate.
 */
public class ValidateGenerate {

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody GenerateRequest request,
            net.officefloor.hq.app.setting.SettingRepository viewerRoles, PeriodRepository repository,
            net.officefloor.hq.app.person.PersonRepository people, Out<ValidGenerate> generate)
            throws InvalidPeriodException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidPeriodException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String from = request == null || request.from() == null ? "" : request.from().trim();
        String to = request == null || request.to() == null ? "" : request.to().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPeriodException("Sign in first.");
        }
        if (id.isEmpty() || !repository.lockSheet(id)) {
            throw new InvalidPeriodException("Load the sheet first.");
        }
        LocalDate fromDay = from.isEmpty() ? people.today(id) : date(from, "from");
        if (to.isEmpty()) {
            throw new InvalidPeriodException("Enter a to-date.");
        }
        LocalDate toDay = date(to, "to");
        if (fromDay.isAfter(toDay)) {
            throw new InvalidPeriodException("The from-date must be on or before the to-date.");
        }
        generate.set(new ValidGenerate(by, id, YearMonth.from(fromDay), YearMonth.from(toDay)));
    }

    private static LocalDate date(String value, String which) throws InvalidPeriodException {
        if (!value.matches("\\d{4}-\\d{2}-\\d{2}")) {
            throw new InvalidPeriodException("Enter a " + which + "-date as yyyy-mm-dd.");
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new InvalidPeriodException("Enter a " + which + "-date as yyyy-mm-dd.");
        }
    }
}
