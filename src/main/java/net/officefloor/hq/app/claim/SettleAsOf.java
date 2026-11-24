package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** The date a claim is settled as of; {@code date} is null for a settle as it stands now (and for every
 *  other status change). */
public record SettleAsOf(LocalDate date) {
}
