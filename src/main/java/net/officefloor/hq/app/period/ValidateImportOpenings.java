package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the pasted opening balances and check each line's form before anything is loaded: a line is
 *  {@code name,period,amount}, the amount of two decimals, 0.00 or more. Blank lines are skipped; a
 *  paste with no line is refused. */
public class ValidateImportOpenings {

    private static final Pattern AMOUNT = Pattern.compile("\\d+\\.\\d{2}");

    public void validate(@RequestBody ImportOpeningsRequest request, Out<ImportedOpenings> imported)
            throws InvalidPeriodException {
        String text = request == null || request.text() == null ? "" : request.text();
        List<ImportedOpenings.Line> lines = new ArrayList<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            if (line.isBlank()) {
                continue;
            }
            int number = i + 1;
            String[] fields = line.split(",", -1);
            if (fields.length != 3) {
                throw new InvalidPeriodException("Line " + number + ": give name,period,amount.");
            }
            String name = fields[0].trim();
            String period = fields[1].trim();
            String amount = fields[2].trim();
            if (name.isEmpty()) {
                throw new InvalidPeriodException("Line " + number + ": the name is blank.");
            }
            if (period.isEmpty()) {
                throw new InvalidPeriodException("Line " + number + ": the period is blank.");
            }
            if (!AMOUNT.matcher(amount).matches()) {
                throw new InvalidPeriodException("Line " + number + ": the amount must have two decimals, 0.00 or more.");
            }
            lines.add(new ImportedOpenings.Line(number, name, period, new BigDecimal(amount)));
        }
        if (lines.isEmpty()) {
            throw new InvalidPeriodException("Paste at least one line of name,period,amount.");
        }
        imported.set(new ImportedOpenings(List.copyOf(lines)));
    }
}
