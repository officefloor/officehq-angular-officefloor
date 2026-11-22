package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a bulk retire by the row retire's rules: a date blank or yyyy-mm-dd, and people selected (a viewer's retires nobody: see ApplyBulkRetire). */
public class ValidateBulkRetire {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody BulkRetireRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<BulkRetireChange> out) throws InvalidPersonException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidPersonException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidPersonException("Sign in first");
        }
        if (settings.isArchived(id)) {
            throw new InvalidPersonException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String raw = request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!raw.isEmpty()) {
            if (!raw.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
                throw new InvalidPersonException("The retirement date must be yyyy-mm-dd");
            }
            try {
                from = LocalDate.parse(raw);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The retirement date must be yyyy-mm-dd");
            }
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (String s : request.personIds() == null ? List.<String>of() : request.personIds()) {
            try {
                ids.add(Long.parseLong(s == null ? "" : s.trim()));
            } catch (NumberFormatException e) {
                throw new InvalidPersonException("No such person: " + s);
            }
        }
        if (ids.isEmpty()) {
            throw new InvalidPersonException("Select the people to retire first");
        }
        out.set(new BulkRetireChange(id, request.user().trim(), ids, from));
    }
}
