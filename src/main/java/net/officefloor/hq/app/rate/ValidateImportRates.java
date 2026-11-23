package net.officefloor.hq.app.rate;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind a rate import and check every line by the rate form's rules before anything is loaded or
 *  written. Blank lines are skipped; an import with no lines is refused. */
public class ValidateImportRates {

    public void validate(@RequestBody ImportRatesRequest request, Out<ImportedRates> body) throws InvalidRateException {
        String text = request == null || request.text() == null ? "" : request.text();
        List<RateInput> lines = new ArrayList<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] f = line.split(",", -1);
            if (f.length < 2 || f.length > 4) {
                throw new InvalidRateException("Line " + (i + 1) + ": give grade,rate,from,to (from and to may be left out).");
            }
            try {
                lines.add(RateRules.check(new RateRequest(f[0], f[1], f.length > 2 ? f[2] : "", f.length > 3 ? f[3] : "")));
            } catch (InvalidRateException e) {
                throw new InvalidRateException("Line " + (i + 1) + ": " + e.getMessage());
            }
        }
        if (lines.isEmpty()) {
            throw new InvalidRateException("Paste at least one line of grade,rate,from,to.");
        }
        body.set(new ImportedRates(lines));
    }
}
