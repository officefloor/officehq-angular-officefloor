package net.officefloor.hq.app.setting;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a delegation before anything is written: a signed-in steward (by the role set, not by a
 * delegation), a loaded sheet, a user name, and a to-date on or after the from-date (blank: today).
 */
public class ValidateDelegation {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody DelegationRequest request,
            SettingRepository repository, Out<ValidDelegation> delegation) throws InvalidSettingException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidSettingException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidSettingException("Load the sheet first.");
        }
        ViewerGuard.refuse(repository, id, by, InvalidSettingException::new);
        if (!SettingRepository.STEWARD.equals(repository.storedRoleOf(id, by))) {
            throw new InvalidSettingException("Only a steward can delegate the steward role.");
        }
        String name = request.delegate() == null ? "" : request.delegate().trim();
        if (name.isEmpty() || name.length() > 200 || name.contains(" ")) {
            throw new InvalidSettingException("Enter a user name without spaces.");
        }
        LocalDate today = repository.today(id);
        LocalDate from = date(request.from(), today, "from-date");
        LocalDate to = date(request.to(), null, "to-date");
        if (to.isBefore(from)) {
            throw new InvalidSettingException("The to-date must be on or after the from-date.");
        }
        delegation.set(new ValidDelegation(by, id, name, from, to));
    }

    private static LocalDate date(String value, LocalDate blank, String what) throws InvalidSettingException {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty()) {
            if (blank != null) return blank;
            throw new InvalidSettingException("Enter a " + what + " as yyyy-mm-dd.");
        }
        try {
            if (!v.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException(v, v, 0);
            return LocalDate.parse(v);
        } catch (DateTimeParseException e) {
            throw new InvalidSettingException("Enter a " + what + " as yyyy-mm-dd.");
        }
    }
}
