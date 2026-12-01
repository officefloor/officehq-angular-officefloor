package net.officefloor.hq.app.person;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Check a flag: only a steward may flag a person, and the reason must not be blank. */
public class ValidateFlag {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository settings,
            @RequestBody @Valid FlagRequest request, Out<ValidFlag> body) throws InvalidPersonException, ViewerRefusedException {
        String id = sheetId.trim();
        String user = request.user().trim();
        Viewers.refuse(settings, id, user);
        if (!SettingsRepository.STEWARD.equals(settings.roleOf(id, user))) {
            throw new InvalidPersonException("Only a steward can flag a person.");
        }
        String reason = request.reason() == null ? "" : request.reason().trim();
        if (reason.isEmpty()) {
            throw new InvalidPersonException("A flag needs a reason.");
        }
        LocalDate until = null;
        if (request.until() != null && !request.until().trim().isEmpty()) {
            try {
                until = LocalDate.parse(request.until().trim());
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The flag's until-date must be a date (yyyy-mm-dd).");
            }
        }
        body.set(new ValidFlag(user, reason, until));
    }
}
