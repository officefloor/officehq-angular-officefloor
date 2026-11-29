package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a hold before anything is written: a loaded sheet, a signed-in user, a from-date as
 * yyyy-mm-dd (blank for the sheet's today) and an optional to-date as yyyy-mm-dd, not before it.
 */
public class ValidateHold {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody HoldRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles,
            PersonRepository repository, Out<ValidHold> body) throws InvalidPersonException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidPersonException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String fromText = request == null || request.from() == null ? "" : request.from().trim();
        String toText = request == null || request.to() == null ? "" : request.to().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPersonException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPersonException("Load the sheet first.");
        }
        LocalDate from = fromText.isEmpty() ? repository.today(id) : parse(fromText);
        LocalDate to = toText.isEmpty() ? null : parse(toText);
        if (to != null && to.isBefore(from)) {
            throw new InvalidPersonException("The hold cannot end before it starts.");
        }
        body.set(new ValidHold(id, by, from, to));
    }

    private static LocalDate parse(String text) throws InvalidPersonException {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidPersonException("Enter the date as yyyy-mm-dd.");
        }
    }
}
