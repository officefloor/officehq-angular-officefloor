package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A person's plan: a claim of {@code amount} on every plan date (the start, then every {@code every} days) up to the end;
 *  {@code generated} is how many claims it has made so far. */
public record Plan(long id, String sheetId, long personId, BigDecimal amount, LocalDate start, int every, LocalDate end,
        int generated) {
}
