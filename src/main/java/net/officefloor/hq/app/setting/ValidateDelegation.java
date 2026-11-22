package net.officefloor.hq.app.setting;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Bind and validate a delegation of the steward role on a sheet that exists: only a steward (by the role assigned, not
 * by a delegation) may delegate, and the to-date may not be before the from-date. A blank from-date is the sheet's
 * today; a blank to-date is the from-date.
 */
public class ValidateDelegation {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody DelegationRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<DelegationChange> out) throws InvalidSettingException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidSettingException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidSettingException("Sign in first");
        }
        String user = request.user().trim();
        if (settings.isArchived(id)) {
            throw new InvalidSettingException(SettingsRepository.ARCHIVED_REFUSED);
        }
        if (settings.assignedRoleOf(id, user) != Role.STEWARD) {
            throw new InvalidSettingException("Only a steward can delegate the steward role");
        }
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidSettingException("A user name is required");
        }
        if (name.length() > 200) {
            throw new InvalidSettingException("A user name is at most 200 characters");
        }
        LocalDate from = date(request.from(), settings.today(id), "from-date");
        LocalDate to = date(request.to(), from, "to-date");
        if (to.isBefore(from)) {
            throw new InvalidSettingException("The to-date cannot be before the from-date");
        }
        out.set(new DelegationChange(id, user, name, from, to));
    }

    private static LocalDate date(String raw, LocalDate blank, String what) throws InvalidSettingException {
        String v = raw == null ? "" : raw.trim();
        if (v.isEmpty()) {
            return blank;
        }
        try {
            return LocalDate.parse(v);
        } catch (DateTimeParseException e) {
            throw new InvalidSettingException("The " + what + " must be a date (yyyy-mm-dd)");
        }
    }
}
