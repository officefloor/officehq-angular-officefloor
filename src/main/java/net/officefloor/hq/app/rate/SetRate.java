package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Set a grade's rate on the sheet. A refused set writes nothing. */
public class SetRate {
    private static final Set<String> GRADES = Set.of("A", "B", "C");

    public void set(@PathVariable("sheetId") String sheetId, @RequestBody RateRequest request,
            SheetRepository sheets, RateRepository rates, Audit audit,
            ObjectResponse<RateResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!GRADES.contains(grade)) throw new InvalidSheetException("Choose a grade: A, B or C.");
        String raw = request.pct() == null ? "" : request.pct().trim();
        if (!raw.matches("\\d{1,3}(\\.\\d{1,2})?"))
            throw new InvalidSheetException("Enter a rate from 0.00 to 100.00, with at most two decimals.");
        BigDecimal pct = new BigDecimal(raw).setScale(2);
        if (pct.compareTo(BigDecimal.valueOf(100)) > 0)
            throw new InvalidSheetException("Enter a rate from 0.00 to 100.00, with at most two decimals.");
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        rates.set(id, grade, pct);
        String shown = pct.toPlainString();
        audit.record("RATE_SET sheet=" + id + " by=" + by + " grade=" + grade + " rate=" + shown);
        response.send(new RateResponse(grade, shown));
    }
}
