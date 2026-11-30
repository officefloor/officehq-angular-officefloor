package net.officefloor.hq.app.rate;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a withdrawal of a rate before anything is written: a signed-in steward, a loaded sheet and a
 * rate set for the grade from the from-date. Publishes the checked withdrawal.
 */
public class ValidateRateWithdraw {
    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("grade") String grade,
            @RequestBody RateWithdrawRequest request, SettingRepository settings, RateRepository repository,
            Out<ValidRateWithdraw> out) throws InvalidRateException {
        ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(), InvalidRateException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String g = grade == null ? "" : grade.trim();
        String from = request == null || request.from() == null ? "" : request.from().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidRateException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidRateException("Load the sheet first.");
        }
        if (!SettingRepository.STEWARD.equals(settings.roleOf(id, by))) {
            throw new InvalidRateException("Only a steward can withdraw a rate.");
        }
        LocalDate day = null;
        if (!from.isEmpty()) {
            try {
                day = LocalDate.parse(from);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("Enter a from-date as yyyy-mm-dd.");
            }
        }
        if (repository.find(id, g, day) == null) {
            throw new InvalidRateException("There is no such rate to withdraw.");
        }
        out.set(new ValidRateWithdraw(by, id, g, day));
    }
}
