package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Withdraws the newest version of a grade's rate from a from-date (a steward only): the version before it, when there
 * is one, applies again; with none the rate is gone. Writes RATE_WITHDRAWN then the rollups, and publishes the sheet.
 */
public class ApplyRateWithdraw {
    public void apply(@PathVariable("sheetId") String sheetId, @RequestBody WithdrawRateRequest request,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidRateException {
        String id = SheetIds.valid(sheetId);
        String by = user == null ? "" : user.trim();
        if (!"steward".equals(repository.role(id, by))) {
            throw new InvalidRateException("Only a steward may withdraw a rate");
        }
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        String fromText = request == null || request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!fromText.isEmpty() && !"start".equals(fromText)) {
            try {
                from = LocalDate.parse(fromText);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("Enter a from-date as yyyy-mm-dd");
            }
        }
        Sheet before = repository.find(id);
        if (!repository.withdrawRate(id, grade, from)) {
            throw new InvalidRateException("No such rate to withdraw");
        }
        audit.rateWithdrawn(id, user, grade, from);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
