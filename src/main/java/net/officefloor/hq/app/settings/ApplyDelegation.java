package net.officefloor.hq.app.settings;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Delegate the steward role to a user for a from-date to a to-date, inclusive, by the sheet's today.
 * Only a steward (by assigned role, not by delegation) may delegate; a to-date before the from-date is refused.
 */
public class ApplyDelegation {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidDelegation request, SheetRepository sheets,
            SettingsRepository settings, DelegationRepository delegations, Audit audit, Out<SettingsResponse> out)
            throws SheetNotFoundException, InvalidSettingException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        if (!SettingsRepository.STEWARD.equals(settings.assignedRole(id, request.user()))) {
            throw new InvalidSettingException("Only a steward can delegate the steward role.");
        }
        LocalDate from = request.from() == null ? today : date(request.from(), "from-date");
        LocalDate to = request.to() == null ? from : date(request.to(), "to-date");
        if (to.isBefore(from)) {
            throw new InvalidSettingException("The to-date must not be before the from-date.");
        }
        delegations.add(id, request.name(), request.user(), from, to);
        audit.change("DELEGATED", id, request.user(), "user=" + request.name(), "from=" + from, "to=" + to);
        out.set(settings.settings(id));
    }

    private static LocalDate date(String text, String what) throws InvalidSettingException {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSettingException("The " + what + " must be a date (yyyy-mm-dd).");
        }
    }
}
