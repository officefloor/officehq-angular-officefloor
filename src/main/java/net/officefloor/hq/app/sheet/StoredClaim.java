package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A claim as stored, with the name of its person. */
public record StoredClaim(String person, BigDecimal amount, LocalDate date, ClaimStatus status) {
}
