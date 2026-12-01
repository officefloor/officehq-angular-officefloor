package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A validated plan body: the start is null when the sheet's today is to be taken. Exactly one of every (days) and day
 * (of the month) is set.
 */
public record ValidPlan(String user, BigDecimal amount, LocalDate start, Integer every, Integer day, LocalDate end) {
}
