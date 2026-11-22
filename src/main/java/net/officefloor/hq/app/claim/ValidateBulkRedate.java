package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a bulk re-date of claims on a sheet that exists; a blank date is the sheet's today. */
public class ValidateBulkRedate {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody BulkRedateRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<BulkRedateChange> out)
            throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        Sheet sheet = id.isEmpty() ? null : sheets.find(id).orElse(null);
        if (sheet == null) {
            throw new InvalidClaimException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidClaimException("Sign in first");
        }
        if (settings.isViewer(id, request.user())) {
            throw new InvalidClaimException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(id)) {
            throw new InvalidClaimException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String raw = request.date() == null ? "" : request.date().trim();
        LocalDate date;
        if (raw.isEmpty()) {
            date = sheet.today();
        } else {
            try {
                date = LocalDate.parse(raw);
            } catch (DateTimeParseException e) {
                throw new InvalidClaimException("The new date must be yyyy-mm-dd");
            }
        }
        List<String> ids = request.claimIds() == null ? List.of() : request.claimIds();
        out.set(new BulkRedateChange(id, request.user().trim(), date, ids));
    }
}
