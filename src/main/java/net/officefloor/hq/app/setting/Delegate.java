package net.officefloor.hq.app.setting;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * A steward (by their own role, not by a delegation) delegates the steward role to a user for a
 * from-date to a to-date, inclusive. Responds with the sheet's delegations. A refused delegation writes nothing.
 */
public class Delegate {
    public void delegate(@PathVariable("sheetId") String sheetId, @RequestBody DelegationRequest request,
            SheetRepository sheets, SettingRepository settings, Audit audit,
            ObjectResponse<List<DelegationResponse>> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        settings.refuseArchived(id);
        if (!"steward".equals(settings.ownRole(id, by)))
            throw new InvalidSheetException("Only a steward can delegate the steward role.");
        String user = request.user() == null ? "" : request.user().trim();
        if (user.isEmpty() || user.length() > 200 || user.contains(" "))
            throw new InvalidSheetException("Enter a user name (no spaces).");
        LocalDate from = date(request.from(), today, "Enter the from-date as yyyy-mm-dd.");
        LocalDate to = date(request.to(), null, "Enter the to-date as yyyy-mm-dd.");
        if (to.isBefore(from)) throw new InvalidSheetException("The to-date cannot be before the from-date.");
        settings.addDelegation(id, user, by, from, to);
        audit.record("DELEGATED sheet=" + id + " by=" + by + " user=" + user + " from=" + from + " to=" + to);
        response.send(settings.delegations(id));
    }

    private static LocalDate date(String text, LocalDate blank, String error) throws InvalidSheetException {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) {
            if (blank == null) throw new InvalidSheetException(error);
            return blank;
        }
        try {
            return LocalDate.parse(t);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException(error);
        }
    }
}
