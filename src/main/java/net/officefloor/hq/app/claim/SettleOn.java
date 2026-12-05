package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** The date a claim is settled as of, on or before the sheet's today; null: now, on the sheet's today. */
public record SettleOn(LocalDate date) {
}
