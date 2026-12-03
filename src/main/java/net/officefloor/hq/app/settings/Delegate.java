package net.officefloor.hq.app.settings;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/delegations: a steward (by assigned role, not by a delegation) delegates the
 * steward role to a user from a from-date to a to-date, inclusive; audit it and answer with the settings.
 */
public class Delegate {
    public void delegate(@PathVariable("sheetId") String sheetId, @RequestBody DelegationRequest request,
            SettingsStore store, SheetStore sheets,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Settings> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        if (!SettingsStore.STEWARD.equals(store.assignedRole(sheet, by))) {
            throw new InvalidSheetRequestException("Only a steward can delegate the steward role.");
        }
        String name = request == null || request.user() == null ? "" : request.user().trim();
        if (name.isEmpty()) {
            throw new InvalidSheetRequestException("Enter a user name.");
        }
        LocalDate today = sheets.today(sheet);
        LocalDate from = date(request.from(), today, "from-date");
        LocalDate to = date(request.to(), today, "to-date");
        if (to.isBefore(from)) {
            throw new InvalidSheetRequestException("The to-date may not be before the from-date.");
        }
        store.addDelegation(sheet, by, name, from, to);
        audit.record("DELEGATED sheet=" + sheet + " by=" + by + " user=" + name + " from=" + from + " to=" + to);
        response.send(store.load(sheet));
    }

    private static LocalDate date(String text, LocalDate today, String what) throws InvalidSheetRequestException {
        String v = text == null ? "" : text.trim();
        if (v.isEmpty()) {
            return today;
        }
        try {
            return LocalDate.parse(v);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetRequestException("Enter the " + what + " as yyyy-mm-dd, or leave it blank.");
        }
    }
}
