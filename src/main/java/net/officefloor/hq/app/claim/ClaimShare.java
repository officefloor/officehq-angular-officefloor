package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/** One holder of a share of a claim: the person (on the claim's sheet) and their share, a percent with two decimals. */
public record ClaimShare(long personId, BigDecimal share) {

    /** The share as stored: "<person id> <share>". */
    String line() {
        return personId + " " + share.setScale(2).toPlainString();
    }

    static ClaimShare parse(String line) {
        String[] parts = line.trim().split(" ");
        return new ClaimShare(Long.parseLong(parts[0]), new BigDecimal(parts[1]).setScale(2));
    }
}
