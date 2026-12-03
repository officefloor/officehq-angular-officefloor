package net.officefloor.hq.app.person;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a bulk hold before anything is written: valid dates and at least one person. As a bulk grade, a viewer's
 * bulk hold holds no one: it answers 0 held and writes nothing. An archived sheet refuses it.
 */
public class ValidateBulkHold {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid BulkHoldRequest request, Out<ValidBulkHold> body)
            throws InvalidPersonException, ViewerRefusedException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (viewerSettings.archived(id)) {
            Viewers.refuse(viewerSettings, sheetId, request.user());
        }
        boolean viewer = SettingsRepository.VIEWER.equals(viewerSettings.roleOf(id,
                request.user() == null ? "" : request.user().trim()));
        LocalDate from = date(request.from(), "from");
        LocalDate to = date(request.to(), "to");
        List<Long> ids = request.personIds() == null ? List.of()
                : new ArrayList<>(new LinkedHashSet<>(request.personIds().stream().filter(Objects::nonNull).toList()));
        if (ids.isEmpty()) {
            throw new InvalidPersonException("Select at least one person to hold.");
        }
        body.set(new ValidBulkHold(request.user().trim(), from, to, viewer ? List.of() : ids));
    }

    private static LocalDate date(String value, String which) throws InvalidPersonException {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new InvalidPersonException("The hold's " + which + "-date must be a date (yyyy-mm-dd).");
        }
    }
}
