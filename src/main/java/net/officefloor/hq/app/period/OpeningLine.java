package net.officefloor.hq.app.period;

import java.math.BigDecimal;

/** One pasted opening balance, checked for shape: its line number, the name and period trimmed, the amount. */
public record OpeningLine(int line, String name, String period, BigDecimal amount) {
}
