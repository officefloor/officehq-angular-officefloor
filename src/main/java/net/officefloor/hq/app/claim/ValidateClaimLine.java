package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Reads the line from the body; refuses an empty label, a quantity that is not a whole number of at least 1 and a
 * unit amount that is not a number of 0 or more with up to two decimals.
 */
public class ValidateClaimLine {
    public void validate(@RequestBody(required = false) ClaimLineRequest request, Out<ValidClaimLine> body)
            throws InvalidClaimException {
        String label = request == null || request.label() == null ? "" : request.label().trim();
        if (label.isEmpty()) {
            throw new InvalidClaimException("A line needs a label.");
        }
        String qtyText = request.qty() == null ? "" : request.qty().trim();
        int qty;
        if (!qtyText.matches("\\d{1,6}") || (qty = Integer.parseInt(qtyText)) < 1) {
            throw new InvalidClaimException("A line's quantity must be a whole number of at least 1.");
        }
        String unitText = request.unit() == null ? "" : request.unit().trim();
        if (!unitText.matches("\\d{1,9}(\\.\\d{1,2})?")) {
            throw new InvalidClaimException("A line's unit amount must be a number with up to two decimals.");
        }
        long unitCents = new BigDecimal(unitText).movePointRight(2).longValueExact();
        body.set(new ValidClaimLine(label, qty, unitCents));
    }
}
