package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A claim a person on a sheet makes: an amount in cents (0 or more), a date and a note. */
public record Claim(long id, String sheetId, long personId, long amountCents, LocalDate date, String note) {
}
