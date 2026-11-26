package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Validates an import of rates: each non-blank line is {@code grade,rate,from,to} (from and to may be blank or
 * absent), passing exactly the rate form's rules. At least one line is required.
 */
public class ValidateImportRates {
    public void validate(@org.springframework.web.bind.annotation.PathVariable("sheetId") String sheetId, @RequestBody ImportRatesRequest request,
            SheetRepository repository, Out<ValidRates> rates) throws InvalidRateException {
        List<String> grades = repository.sheetGrades(sheetId);
        String text = request == null || request.text() == null ? "" : request.text();
        List<ValidRate> lines = new ArrayList<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            if (line.isBlank()) {
                continue;
            }
            String[] f = line.split(",", -1);
            String where = "Line " + (i + 1) + ": ";
            if (f.length > 4) {
                throw new InvalidRateException(where + "A line is grade,rate,from,to");
            }
            try {
                lines.add(ValidateRate.check(new RateRequest(f[0], f.length > 1 ? f[1] : null,
                        f.length > 2 ? f[2] : null, f.length > 3 ? f[3] : null), grades));
            } catch (InvalidRateException e) {
                throw new InvalidRateException(where + e.getMessage());
            }
        }
        if (lines.isEmpty()) {
            throw new InvalidRateException("Paste at least one line of grade,rate,from,to");
        }
        rates.set(new ValidRates(lines));
    }
}
