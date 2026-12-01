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
 * Checks a bulk retire before anything is written: a valid from-date (blank: the sheet's today) and at
 * least one person. As a bulk grade, a viewer's bulk retire retires no one: it answers 0 retired and
 * writes nothing. An archived sheet refuses it.
 */
public class ValidateBulkRetire {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid BulkRetireRequest request, Out<BulkRetireRequest> body)
            throws InvalidPersonException, ViewerRefusedException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (viewerSettings.archived(id)) {
            Viewers.refuse(viewerSettings, sheetId, request.user());
        }
        boolean viewer = SettingsRepository.VIEWER.equals(viewerSettings.roleOf(id, request.user().trim()));
        String from = request.from() == null || request.from().isBlank() ? null : request.from().trim();
        if (from != null) {
            try {
                from = LocalDate.parse(from).toString();
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The retirement date must be a date (yyyy-mm-dd).");
            }
        }
        List<Long> ids = request.personIds() == null ? List.of()
                : new ArrayList<>(new LinkedHashSet<>(request.personIds().stream().filter(Objects::nonNull).toList()));
        if (ids.isEmpty()) {
            throw new InvalidPersonException("Select at least one person to retire.");
        }
        body.set(new BulkRetireRequest(request.user().trim(), from, viewer ? List.of() : ids));
    }
}
