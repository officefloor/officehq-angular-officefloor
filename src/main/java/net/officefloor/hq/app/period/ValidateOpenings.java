package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Split an opening balances paste into its lines (blank lines skipped) and check each is
 * name,period,amount with an amount of two decimals, 0.00 or more. Nothing is written here.
 */
public class ValidateOpenings {

    private static final Pattern AMOUNT = Pattern.compile("\\d+\\.\\d{2}");

    public void validate(@RequestBody OpeningRequest request, Out<OpeningLines> lines) throws InvalidSheetRequestException {
        String text = request == null || request.text() == null ? "" : request.text();
        String[] raw = text.split("\r?\n|\r", -1);
        List<OpeningLine> checked = new ArrayList<>();
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            if (line.isBlank()) {
                continue;
            }
            int number = i + 1;
            String[] parts = line.split(",", -1);
            if (parts.length != 3) {
                throw new InvalidSheetRequestException("Line " + number + ": enter name,period,amount.");
            }
            String name = parts[0].trim();
            String period = parts[1].trim();
            String amount = parts[2].trim();
            if (name.isEmpty() || period.isEmpty()) {
                throw new InvalidSheetRequestException("Line " + number + ": enter name,period,amount.");
            }
            if (!AMOUNT.matcher(amount).matches()) {
                throw new InvalidSheetRequestException("Line " + number + ": the amount must have two decimals, 0.00 or more.");
            }
            checked.add(new OpeningLine(number, name, period, new BigDecimal(amount).setScale(2)));
        }
        if (checked.isEmpty()) {
            throw new InvalidSheetRequestException("Paste at least one line of name,period,amount.");
        }
        lines.set(new OpeningLines(checked));
    }
}
