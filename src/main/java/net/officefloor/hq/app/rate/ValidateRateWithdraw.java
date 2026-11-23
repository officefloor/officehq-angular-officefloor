package net.officefloor.hq.app.rate;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and check a withdrawal of a grade's rate: by a steward only, of a rate that is on the sheet. */
public class ValidateRateWithdraw {
    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("grade") String grade,
            @RequestBody RateWithdrawRequest request, SettingsRepository settings, SheetRepository sheets,
            RateRepository rates, Out<RateWithdrawal> out) throws InvalidRateException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidRateException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidRateException("Sign in first");
        }
        String user = request.user().trim();
        if (settings.isArchived(id)) {
            throw new InvalidRateException(SettingsRepository.ARCHIVED_REFUSED);
        }
        if (settings.roleOf(id, user) != Role.STEWARD) {
            throw new InvalidRateException("Only a steward can withdraw a rate");
        }
        String g = grade == null ? "" : grade.trim();
        String raw = request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!raw.isEmpty() && !raw.equals("start")) {
            try {
                from = LocalDate.parse(raw);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("The from-date must be yyyy-mm-dd");
            }
        }
        if (rates.find(id, g, from).isEmpty()) {
            throw new InvalidRateException("There is no such rate to withdraw");
        }
        out.set(new RateWithdrawal(id, user, g, from));
    }
}
