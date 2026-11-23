package net.officefloor.hq.app.person;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Bind and validate a bulk hold by the row hold's rules (dates blank or yyyy-mm-dd, the to-date not before the
 * from-date) and people selected. A viewer's bulk hold holds nobody: see ApplyBulkHold.
 */
public class ValidateBulkHold {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody BulkHoldRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<BulkHoldChange> out) throws InvalidPersonException {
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
        HoldChange hold = ValidateHold.check(id, request.user().trim(), request.from(), request.to(), sheets);
        Set<Long> ids = new LinkedHashSet<>();
        for (String s : request.personIds() == null ? List.<String>of() : request.personIds()) {
            try {
                ids.add(Long.parseLong(s == null ? "" : s.trim()));
            } catch (NumberFormatException e) {
                throw new InvalidPersonException("No such person: " + s);
            }
        }
        if (ids.isEmpty()) {
            throw new InvalidPersonException("Select the people to hold first");
        }
        out.set(new BulkHoldChange(ids, hold));
    }
}
