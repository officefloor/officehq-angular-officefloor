package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/** A checked share request: the person to share the claim with and their share. */
public record ShareInput(long personId, BigDecimal share) {
}
