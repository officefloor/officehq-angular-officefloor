package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A claim as stored, with the name of its person and its number (null when it has none). */
public record StoredClaim(String person, BigDecimal amount, LocalDate date, ClaimStatus status, Integer number) {
}
