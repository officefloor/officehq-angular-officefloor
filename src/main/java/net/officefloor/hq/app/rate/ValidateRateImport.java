package net.officefloor.hq.app.rate;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Reads the imported lines (grade,rate,from,to; blank lines are skipped) and checks each with exactly the rate
 * form's rules. Throws on the first line that fails, or when there is no line, so nothing is set; otherwise
 * publishes the checked rates in order.
 */
public class ValidateRateImport {
    public void validate(@org.springframework.web.bind.annotation.PathVariable("sheetId") String sheetId, net.officefloor.hq.app.grade.GradeRepository grades, @RequestBody RateImportRequest request, Out<ImportedRates> checked)
            throws InvalidRateException {
        String text = request == null || request.text() == null ? "" : request.text();
        List<ValidRate> rates = new ArrayList<>();
        String[] raw = text.split("\\r?\\n", -1);
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            if (line.isBlank()) continue;
            String at = "Line " + (i + 1) + ": ";
            String[] f = line.split(",", -1);
            if (f.length < 2 || f.length > 4) {
                throw new InvalidRateException(at + "give grade,rate,from,to.");
            }
            try {
                rates.add(RateRules.check(f[0],
                        new RateRequest(f[1], f.length > 2 ? f[2] : "", f.length > 3 ? f[3] : ""), g -> grades.isGrade(sheetId, g)));
            } catch (InvalidRateException e) {
                throw new InvalidRateException(at + e.getMessage());
            }
        }
        if (rates.isEmpty()) {
            throw new InvalidRateException("Paste at least one line of grade,rate,from,to.");
        }
        checked.set(new ImportedRates(rates));
    }
}
