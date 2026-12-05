package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Delegates the steward role by the sheet's today: refused, changing nothing, when the user delegating is not a
 * steward in their own right or the to-date is before the from-date (a blank date is the sheet's today).
 */
public class SaveDelegation {
    public DelegationResponse save(@Val DelegationRequest body, @Val Sheet sheet, HttpServletRequest request,
            SettingsRepository repository) throws InvalidSettingException {
        String by = AuditLine.user(request);
        if (!"steward".equals(repository.ownRole(sheet.id(), by))) {
            throw new InvalidSettingException("Only a steward can delegate the steward role.");
        }
        LocalDate from = body.from().isEmpty() ? sheet.todayDate() : LocalDate.parse(body.from());
        LocalDate to = body.to().isEmpty() ? sheet.todayDate() : LocalDate.parse(body.to());
        if (to.isBefore(from)) {
            throw new InvalidSettingException("The to-date must not be before the from-date.");
        }
        repository.addDelegation(sheet.id(), body.user(), from, to, by);
        return new DelegationResponse(body.user(), from.toString(), to.toString(), by);
    }
}
