package net.officefloor.hq.app.settings;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/delegations: a steward (by the role set, not by a delegation)
 *  delegates the steward role to a user name for a from-date to a to-date, inclusive, by the sheet's
 *  today; returns the sheet's settings. */
public class Delegate {
    public void delegate(@PathVariable("sheetId") String sheetId, @RequestBody DelegationRequest request,
            SheetStore sheets, SettingsStore store, Audit audit, ObjectResponse<Settings> response)
            throws InvalidSettingException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String name = request == null || request.name() == null ? "" : request.name().trim();
        String fromText = request == null || request.from() == null ? "" : request.from().trim();
        String toText = request == null || request.to() == null ? "" : request.to().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidSettingException("Sign in first.");
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidSettingException("Load the sheet first.");
        if (store.archived(sheet)) throw new InvalidSettingException(Role.ARCHIVED_REFUSED);
        if (!Role.STEWARD.equals(store.roleSet(sheet, user)))
            throw new InvalidSettingException("Only a steward can delegate the steward role.");
        if (name.isEmpty()) throw new InvalidSettingException("Enter a user name.");
        if (name.length() > 200) throw new InvalidSettingException("A user name is at most 200 characters.");
        LocalDate from = fromText.isEmpty() ? today : date(fromText, "from-date");
        if (toText.isEmpty()) throw new InvalidSettingException("Enter a to-date.");
        LocalDate to = date(toText, "to-date");
        if (to.isBefore(from)) throw new InvalidSettingException("The to-date cannot be before the from-date.");
        store.delegate(sheet, name, from, to, user);
        audit.change("DELEGATED", sheet, user, "user=" + name, "from=" + from, "to=" + to);
        response.send(store.get(sheet));
    }

    private static LocalDate date(String text, String what) throws InvalidSettingException {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSettingException("Enter the " + what + " as yyyy-mm-dd.");
        }
    }
}
