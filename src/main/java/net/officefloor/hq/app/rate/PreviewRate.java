package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.util.Set;
import java.util.regex.Pattern;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Preview a candidate rate for a grade: the open claims whose due would differ, and by how much in all. */
public class PreviewRate {
    private static final Set<String> GRADES = Set.of("A", "B", "C");
    private static final Pattern PCT = Pattern.compile("^(\\d{1,5}(\\.\\d{0,2})?|\\.\\d{1,2})$");

    /** The preview: {@code diff} is new due minus current due, two decimals. */
    public record RatePreviewResponse(int count, String diff) {
    }

    public void preview(@PathVariable("sheetId") String sheetId, @PathVariable("grade") String grade,
            @RequestParam(value = "rate", required = false) String rate, SheetRepository sheets, Rollup rollup,
            ObjectResponse<RatePreviewResponse> response) throws InvalidRateException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidRateException("Load the sheet first");
        }
        String g = grade == null ? "" : grade.trim();
        if (!GRADES.contains(g)) {
            throw new InvalidRateException("The grade must be A, B or C");
        }
        String r = rate == null ? "" : rate.trim();
        if (r.isEmpty()) {
            throw new InvalidRateException("A rate is required");
        }
        if (!PCT.matcher(r).matches()) {
            throw new InvalidRateException("The rate must be a percent, 0.00 or more, with at most two decimals");
        }
        Rollup.Preview p = rollup.preview(id, g, new BigDecimal(r));
        response.send(new RatePreviewResponse(p.count(), p.diff().toPlainString()));
    }
}
