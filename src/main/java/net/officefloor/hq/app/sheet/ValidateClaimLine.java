package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a claim line: a label (trimmed, not blank, at most 200 characters), a quantity (a whole number, at least
 *  1) and a unit amount (a number with at most two decimals, not negative). */
public class ValidateClaimLine {
    private static final Pattern QTY = Pattern.compile("\\d{1,6}");
    private static final Pattern UNIT = Pattern.compile("\\d{1,10}(\\.\\d{1,2})?");

    public void validate(@RequestBody ClaimLineRequest request, Out<ValidClaimLine> line) throws InvalidClaimException {
        String label = request == null || request.label() == null ? "" : request.label().trim();
        String qty = request == null || request.qty() == null ? "" : request.qty().trim();
        String unit = request == null || request.unit() == null ? "" : request.unit().trim();
        if (label.isEmpty()) {
            throw new InvalidClaimException("Enter a label for the line");
        }
        if (label.length() > 200) {
            throw new InvalidClaimException("A line's label is at most 200 characters");
        }
        if (!QTY.matcher(qty).matches() || Integer.parseInt(qty) < 1) {
            throw new InvalidClaimException("A line's quantity is a whole number, at least 1");
        }
        if (!UNIT.matcher(unit).matches()) {
            throw new InvalidClaimException("A line's unit amount is a number with at most two decimals");
        }
        line.set(new ValidClaimLine(label, Integer.parseInt(qty), new BigDecimal(unit).setScale(2)));
    }
}
