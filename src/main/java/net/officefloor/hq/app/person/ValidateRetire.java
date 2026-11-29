package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a retirement before anything is written: a loaded sheet, a signed-in user and a date as
 * yyyy-mm-dd (blank for the sheet's today).
 */
public class ValidateRetire {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody RetireRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles,
            PersonRepository repository, Out<ValidRetire> body) throws InvalidPersonException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidPersonException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String from = request == null || request.from() == null ? "" : request.from().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPersonException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPersonException("Load the sheet first.");
        }
        LocalDate day;
        if (from.isEmpty()) {
            day = repository.today(id);
        } else {
            try {
                day = LocalDate.parse(from);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("Enter the date as yyyy-mm-dd.");
            }
        }
        body.set(new ValidRetire(id, by, day));
    }
}
