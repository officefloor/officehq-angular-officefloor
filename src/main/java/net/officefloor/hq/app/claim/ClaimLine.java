package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/** A line of a claim: a label (trimmed, on one line, not empty), a quantity (a whole number, at least 1)
 *  and a unit amount (two decimals). */
public record ClaimLine(String label, int qty, BigDecimal unit) {

    /** The line's amount: its quantity times its unit amount. */
    public BigDecimal total() {
        return unit.multiply(BigDecimal.valueOf(qty)).setScale(2);
    }

    /** As the screen shows it: "<label> <qty> x <unit>". */
    public String shown() {
        return label + " " + qty + " x " + unit.setScale(2).toPlainString();
    }

    /** As stored: "<qty>|<unit>|<label>". */
    String stored() {
        return qty + "|" + unit.setScale(2).toPlainString() + "|" + label;
    }

    static ClaimLine parse(String stored) {
        String[] parts = stored.split("\\|", 3);
        return new ClaimLine(parts[2], Integer.parseInt(parts[0]), new BigDecimal(parts[1]).setScale(2));
    }
}
