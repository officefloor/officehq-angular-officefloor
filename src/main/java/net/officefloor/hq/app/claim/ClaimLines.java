package net.officefloor.hq.app.claim;

import java.util.List;
import java.util.regex.Pattern;

/** Validates a claim line and totals a claim's lines. */
final class ClaimLines {

    private static final Pattern QTY = Pattern.compile("\\d{1,6}");
    private static final Pattern UNIT = Pattern.compile("\\d{1,10}(\\.\\d{1,2})?");

    private ClaimLines() {
    }

    /** The total of quantity times unit amount over the lines, in cents. */
    static long total(List<ClaimLine> lines) {
        long cents = 0;
        for (ClaimLine l : lines) cents += l.qty() * cents(l.unit());
        return cents;
    }

    /** A quantity: a whole number, at least 1. */
    static int qty(String raw) throws InvalidClaimException {
        String q = raw == null ? "" : raw.trim();
        if (q.isEmpty()) throw new InvalidClaimException("Enter a quantity.");
        if (!QTY.matcher(q).matches() || Integer.parseInt(q) < 1)
            throw new InvalidClaimException("Enter a quantity as a whole number of at least 1.");
        return Integer.parseInt(q);
    }

    /** A unit amount with up to two decimals, in cents. */
    static long unit(String raw) throws InvalidClaimException {
        String u = raw == null ? "" : raw.trim();
        if (u.isEmpty()) throw new InvalidClaimException("Enter a unit amount.");
        if (!UNIT.matcher(u).matches()) throw new InvalidClaimException("Enter a unit amount with up to two decimals.");
        return cents(u);
    }

    private static long cents(String amount) {
        String[] parts = amount.split("\\.");
        long cents = Long.parseLong(parts[0]) * 100;
        if (parts.length > 1) cents += Long.parseLong(parts[1].length() == 1 ? parts[1] + "0" : parts[1]);
        return cents;
    }
}
