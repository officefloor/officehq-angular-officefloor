package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Set a grade's rate (from a date, or from the beginning of time) on the sheet. A refused set writes nothing. */
public class SetRate {
    private static final Set<String> GRADES = Set.of("A", "B", "C");

    public void set(@PathVariable("sheetId") String sheetId, @RequestBody RateRequest request,
            SheetRepository sheets, RateRepository rates, Audit audit, Rollup rollup,
            net.officefloor.hq.app.setting.SettingRepository settings, ObjectResponse<RateResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!GRADES.contains(grade)) throw new InvalidSheetException("Choose a grade: A, B or C.");
        String raw = request.pct() == null ? "" : request.pct().trim();
        if (!raw.matches("\\d{1,3}(\\.\\d{1,2})?"))
            throw new InvalidSheetException("Enter a rate from 0.00 to 100.00, with at most two decimals.");
        BigDecimal pct = new BigDecimal(raw).setScale(2);
        if (pct.compareTo(BigDecimal.valueOf(100)) > 0)
            throw new InvalidSheetException("Enter a rate from 0.00 to 100.00, with at most two decimals.");
        String rawFrom = request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!rawFrom.isEmpty()) {
            try {
                from = LocalDate.parse(rawFrom);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetException("Enter the from-date as yyyy-mm-dd, or leave it blank.");
            }
        }
        String rawTo = request.to() == null ? "" : request.to().trim();
        LocalDate to = null;
        if (!rawTo.isEmpty()) {
            try {
                to = LocalDate.parse(rawTo);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetException("Enter the to-date as yyyy-mm-dd, or leave it blank.");
            }
            if (from != null && to.isBefore(from))
                throw new InvalidSheetException("The to-date cannot be before the from-date.");
        }
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        rates.set(id, grade, from, to, pct);
        String shown = pct.toPlainString();
        String fromShown = from == null ? null : from.toString();
        String toShown = to == null ? null : to.toString();
        audit.record("RATE_SET sheet=" + id + " by=" + by + " grade=" + grade + " rate=" + shown
                + (fromShown == null ? "" : " from=" + fromShown)
                + (toShown == null ? "" : " to=" + toShown));
        rollup.report(id, by, figuresBefore);
        response.send(new RateResponse(grade, shown, fromShown, toShown));
    }
}
