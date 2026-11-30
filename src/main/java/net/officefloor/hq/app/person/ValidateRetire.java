package net.officefloor.hq.app.person;

import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateRetire {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, @RequestBody @Valid RetireRequest request, Out<ValidRetire> body)
            throws InvalidPersonException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        LocalDate date = null;
        if (request.date() != null && !request.date().trim().isEmpty()) {
            try {
                date = LocalDate.parse(request.date().trim());
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The retirement date must be a date (yyyy-mm-dd).");
            }
        }
        body.set(new ValidRetire(request.user().trim(), date));
    }
}
