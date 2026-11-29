package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks an add of a period before anything is written: a signed-in user, a loaded sheet, a name not
 * blank and not already used on the sheet (ignoring case), a from-date (blank for the sheet's today)
 * and a to-date as yyyy-mm-dd with the from on or before the to, and no shared day with another
 * period on the sheet, and a cap (blank for none) that is a whole number of at least 1. Publishes the
 * checked period.
 */
public class ValidatePeriod {

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PeriodRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles,
            PeriodRepository repository, net.officefloor.hq.app.person.PersonRepository people,
            Out<ValidPeriod> period) throws InvalidPeriodException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidPeriodException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String name = request == null || request.name() == null ? "" : request.name().trim();
        String from = request == null || request.from() == null ? "" : request.from().trim();
        String to = request == null || request.to() == null ? "" : request.to().trim();
        String capText = request == null || request.cap() == null ? "" : request.cap().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPeriodException("Sign in first.");
        }
        if (id.isEmpty() || !repository.lockSheet(id)) {
            throw new InvalidPeriodException("Load the sheet first.");
        }
        if (name.isEmpty()) {
            throw new InvalidPeriodException("Enter a name.");
        }
        if (name.length() > 200) {
            throw new InvalidPeriodException("Enter a name of at most 200 characters.");
        }
        LocalDate fromDay = from.isEmpty() ? people.today(id) : date(from, "from");
        if (to.isEmpty()) {
            throw new InvalidPeriodException("Enter a to-date.");
        }
        LocalDate toDay = date(to, "to");
        if (fromDay.isAfter(toDay)) {
            throw new InvalidPeriodException("The from-date must be on or before the to-date.");
        }
        Integer cap = null;
        if (!capText.isEmpty()) {
            if (!capText.matches("\\d{1,6}") || Integer.parseInt(capText) < 1) {
                throw new InvalidPeriodException("Enter the cap as a whole number of at least 1, or leave it blank.");
            }
            cap = Integer.parseInt(capText);
        }
        if (repository.nameTaken(id, name)) {
            throw new InvalidPeriodException("That name is already in use on this sheet.");
        }
        if (repository.overlaps(id, fromDay, toDay)) {
            throw new InvalidPeriodException("That period overlaps another period on this sheet.");
        }
        period.set(new ValidPeriod(by, id, name, fromDay, toDay, cap));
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
