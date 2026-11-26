package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;

/** A line of a paste of opening balances, checked for its form: the name (or alias), period and amount given. */
public record PastedOpening(String name, String period, BigDecimal amount) {
}
