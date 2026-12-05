package net.officefloor.hq.app.plan;

import java.time.LocalDate;

/**
 * A person's plan: an amount in cents, a start date, every N days (at least 1) and an end date (not before the
 * start), with how many claims it has made so far.
 */
public record Plan(long id, String sheetId, long personId, long amountCents, LocalDate start, int every,
        LocalDate end, int generated) {
}
