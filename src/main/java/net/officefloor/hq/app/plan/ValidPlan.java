package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A validated plan body: the start is null when the sheet's today is to be taken. */
public record ValidPlan(String user, BigDecimal amount, LocalDate start, int every, LocalDate end) {
}
