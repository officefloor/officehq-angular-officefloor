package net.officefloor.hq.app.rate;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/rates/withdraw: withdraw the newest version of a grade's rate from a from-date
 * (stewards only): the version before it applies again, or with none the rate is gone; audit it and answer
 * with the sheet's rates.
 */
public class WithdrawRate {
    public void withdraw(@PathVariable("sheetId") String sheetId, @RequestBody RateWithdrawRequest request,
            RateStore store, SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<java.util.List<Rate>> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        if (!SettingsStore.STEWARD.equals(settings.role(sheet, by))) {
            throw new InvalidSheetRequestException("Only a steward may withdraw a rate.");
        }
        String grade = request == null || request.grade() == null ? "" : request.grade().trim().toUpperCase();
        String rawFrom = request == null || request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!rawFrom.isEmpty()) {
            try {
                from = LocalDate.parse(rawFrom);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetRequestException("Enter a from-date as yyyy-mm-dd.");
            }
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        if (!store.withdraw(sheet, grade, from)) {
            throw new InvalidSheetRequestException("There is no such rate to withdraw.");
        }
        audit.record("RATE_WITHDRAWN sheet=" + sheet + " by=" + by + " grade=" + grade
                + (from == null ? "" : " from=" + from));
        rollup.report(sheet, by, before);
        response.send(store.withInherited(sheet));
    }
}
