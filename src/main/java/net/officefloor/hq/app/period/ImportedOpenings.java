package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.util.List;

/** The lines of a paste of opening balances, their form checked: each line's number, name, period and amount. */
public record ImportedOpenings(List<Line> lines) {

    public record Line(int number, String name, String period, BigDecimal amount) {
    }
}
