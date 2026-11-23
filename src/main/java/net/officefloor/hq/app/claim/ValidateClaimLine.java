package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind a claim line and check it before anything is loaded: a label (not empty once trimmed), a
 *  quantity (a whole number, at least 1) and a unit amount (a number with up to two decimals). */
public class ValidateClaimLine {

    private static final Pattern QTY = Pattern.compile("\\d{1,6}");

    private static final Pattern UNIT = Pattern.compile("\\d{1,10}(\\.\\d{1,2})?");

    public void validate(@RequestBody ClaimLineRequest request, Out<ClaimLine> lineOut) throws InvalidClaimException {
        String label = request == null || request.label() == null ? ""
                : request.label().replaceAll("[\\r\\n\\t]+", " ").trim();
        if (label.isEmpty()) {
            throw new InvalidClaimException("Give the line a label.");
        }
        String qty = request.qty() == null ? "" : request.qty().trim();
        if (!QTY.matcher(qty).matches() || Integer.parseInt(qty) < 1) {
            throw new InvalidClaimException("The quantity must be a whole number, at least 1.");
        }
        String unit = request.unit() == null ? "" : request.unit().trim();
        if (!UNIT.matcher(unit).matches()) {
            throw new InvalidClaimException("The unit amount must be a number with up to two decimals.");
        }
        lineOut.set(new ClaimLine(label, Integer.parseInt(qty), new BigDecimal(unit).setScale(2)));
    }
}
