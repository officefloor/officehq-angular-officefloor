package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * A steward withdraws a rate (RATE_WITHDRAWN grade= from=): the newest version of that grade and from-date is
 * removed, so the version before it, when there is one, applies again; with none the rate is gone. Anyone else,
 * or a grade and from-date with no rate, is refused and nothing changes.
 */
public class WithdrawRate {
    public void withdraw(@PathVariable("sheetId") String sheetId, @RequestBody RateWithdrawRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        store.ensure(id);
        String by = user == null ? null : user.trim();
        if (by == null || by.isEmpty() || !"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward can withdraw a rate.");
        }
        Archives.refuse(id, store);
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        String f = request == null || request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!f.isEmpty() && !"start".equals(f)) {
            try {
                from = LocalDate.parse(f);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetException("The from-date must be a date (yyyy-mm-dd).");
            }
        }
        Rollup before = Rollup.of(id, store);
        if (!store.withdrawRate(id, grade, from)) {
            throw new InvalidSheetException("There is no such rate to withdraw.");
        }
        String line = AuditLines.line("RATE_WITHDRAWN", id, user, "grade=" + grade);
        if (from != null) {
            line += " from=" + from;
        }
        audit.record(line);
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}
