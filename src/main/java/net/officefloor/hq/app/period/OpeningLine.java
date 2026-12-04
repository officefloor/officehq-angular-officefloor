package net.officefloor.hq.app.period;

import java.math.BigDecimal;

/** One pasted opening balance line, its form checked: the name or alias, the period name and the amount. */
public record OpeningLine(int number, String name, String period, BigDecimal amount) {
}
