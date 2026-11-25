package net.officefloor.hq.app.rate;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/rates/withdraw: a steward withdraws the newest version of a grade's rate
 *  from a from-date. The version before it, when there is one, applies again; otherwise the rate is
 *  gone. Anyone else is refused, writing nothing. Writes RATE_WITHDRAWN grade=&lt;grade&gt; [from=&lt;date&gt;],
 *  then the rollup lines. */
public class WithdrawRate {
    public void withdraw(@PathVariable("sheetId") String sheetId, @RequestBody RateWithdrawRequest request,
            SheetStore sheets, SettingsStore settings, RateStore store, Audit audit, Rollup rollup,
            ObjectResponse<RateWithdrawn> response) throws InvalidRateException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        String fromText = request == null || request.from() == null ? "" : request.from().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidRateException("Sign in first.");
        if (sheets.today(sheet) == null) throw new InvalidRateException("Load the sheet first.");
        if (settings.archived(sheet)) throw new InvalidRateException(Role.ARCHIVED_REFUSED);
        if (!Role.STEWARD.equals(settings.role(sheet, user)))
            throw new InvalidRateException("Only a steward can withdraw a rate.");
        LocalDate from = null;
        if (!fromText.isEmpty() && !"start".equals(fromText)) {
            try {
                from = LocalDate.parse(fromText);
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidRateException("Enter the from-date as yyyy-mm-dd.");
            }
        }
        if (!store.exists(sheet, grade, from)) throw new InvalidRateException("There is no such rate to withdraw.");
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Rate restored = store.withdraw(sheet, grade, from);
        if (from == null) audit.change("RATE_WITHDRAWN", sheet, user, "grade=" + grade);
        else audit.change("RATE_WITHDRAWN", sheet, user, "grade=" + grade, "from=" + from);
        rollup.audit(sheet, user, before);
        response.send(new RateWithdrawn(grade, from == null ? null : from.toString(), restored));
    }
}
