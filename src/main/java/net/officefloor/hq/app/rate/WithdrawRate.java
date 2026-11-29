package net.officefloor.hq.app.rate;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * A steward withdraws a rate's newest version (grade and from-date): the version before it, when there is one,
 * applies again; with none the rate is gone. Writes RATE_WITHDRAWN and reports the figures it changed. Anyone
 * but a steward, or a rate that does not exist, is refused and writes nothing. Responds with the sheet's rates.
 */
public class WithdrawRate {
    public void withdraw(@PathVariable("sheetId") String sheetId, @RequestBody RateWithdrawRequest request,
            RateRepository rates, SettingRepository settings, Audit audit, Rollup rollup,
            ObjectResponse<List<RateResponse>> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward can withdraw a rate.");
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        String fromText = request == null || request.from() == null ? "" : request.from().trim();
        LocalDate from;
        try {
            from = fromText.isEmpty() || "start".equals(fromText) ? null : LocalDate.parse(fromText);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter the from-date as yyyy-mm-dd, or leave it blank.");
        }
        if (grade.isEmpty() || rates.one(id, grade, from) == null)
            throw new InvalidSheetException("No such rate.");
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        rates.withdraw(id, grade, from);
        audit.record("RATE_WITHDRAWN sheet=" + id + " by=" + by + " grade=" + grade
                + (from == null ? "" : " from=" + from));
        rollup.report(id, by, figuresBefore);
        response.send(rates.effective(id));
    }
}
