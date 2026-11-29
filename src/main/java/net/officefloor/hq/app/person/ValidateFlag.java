package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a flag before anything is written: a loaded sheet, a signed-in steward, a reason and an
 * until-date as yyyy-mm-dd (blank for the sheet's today).
 */
public class ValidateFlag {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody FlagRequest request,
            SettingRepository settings, PersonRepository repository, Out<ValidFlag> body) throws InvalidPersonException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(),
                InvalidPersonException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String reason = request == null || request.reason() == null ? "" : request.reason().trim();
        String until = request == null || request.until() == null ? "" : request.until().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPersonException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPersonException("Load the sheet first.");
        }
        if (!SettingRepository.STEWARD.equals(settings.roleOf(id, by))) {
            throw new InvalidPersonException("Only a steward can flag a person.");
        }
        if (reason.isEmpty()) {
            throw new InvalidPersonException("Enter a reason for the flag.");
        }
        if (reason.length() > 500) {
            throw new InvalidPersonException("Keep the reason to 500 characters.");
        }
        LocalDate day;
        if (until.isEmpty()) {
            day = repository.today(id);
        } else {
            try {
                day = LocalDate.parse(until);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("Enter the until date as yyyy-mm-dd.");
            }
        }
        body.set(new ValidFlag(id, by, reason, day));
    }

}
