package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Validates the form of a paste of opening balances: each non-blank line is {@code name,period,amount}, the name and
 * period given and the amount of two decimals, 0.00 or more. At least one line is required.
 */
public class ValidateImportOpenings {
    private static final Pattern AMOUNT = Pattern.compile("\\d+\\.\\d{2}");

    public void validate(@RequestBody ImportOpeningsRequest request, Out<ValidOpenings> openings)
            throws InvalidOpeningException {
        String text = request == null || request.text() == null ? "" : request.text();
        List<PastedOpening> lines = new ArrayList<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            if (line.isBlank()) {
                continue;
            }
            String where = "Line " + (i + 1) + ": ";
            String[] f = line.split(",", -1);
            if (f.length != 3) {
                throw new InvalidOpeningException(where + "A line is name,period,amount");
            }
            String name = f[0].trim();
            String period = f[1].trim();
            String amount = f[2].trim();
            if (name.isEmpty()) {
                throw new InvalidOpeningException(where + "A name is required");
            }
            if (period.isEmpty()) {
                throw new InvalidOpeningException(where + "A period is required");
            }
            if (!AMOUNT.matcher(amount).matches()) {
                throw new InvalidOpeningException(where + "The amount must have two decimals and be 0.00 or more");
            }
            lines.add(new PastedOpening(name, period, new BigDecimal(amount)));
        }
        if (lines.isEmpty()) {
            throw new InvalidOpeningException("Paste at least one line of name,period,amount");
        }
        openings.set(new ValidOpenings(lines));
    }
}
