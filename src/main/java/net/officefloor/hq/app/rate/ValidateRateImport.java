package net.officefloor.hq.app.rate;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Split a rate import into its lines (blank lines skipped) and check each by the rate form's rules.
 * Nothing is written here.
 */
public class ValidateRateImport {
    public void validate(@RequestBody RateImportRequest request, Out<RateImportLines> lines)
            throws InvalidSheetRequestException {
        String text = request == null || request.text() == null ? "" : request.text();
        String[] raw = text.split("\r?\n|\r", -1);
        List<RateFields> checked = new ArrayList<>();
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            if (line.isBlank()) {
                continue;
            }
            int number = i + 1;
            String[] parts = line.split(",", -1);
            if (parts.length < 2 || parts.length > 4) {
                throw new InvalidSheetRequestException("Line " + number + ": enter grade,rate,from,to.");
            }
            try {
                checked.add(RateRules.check(new RateRequest(parts[0], parts[1],
                        parts.length > 2 ? parts[2] : "", parts.length > 3 ? parts[3] : "")));
            } catch (InvalidSheetRequestException e) {
                throw new InvalidSheetRequestException("Line " + number + ": " + e.getMessage());
            }
        }
        if (checked.isEmpty()) {
            throw new InvalidSheetRequestException("Paste at least one line of grade,rate,from,to.");
        }
        lines.set(new RateImportLines(checked));
    }
}
