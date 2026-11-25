package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;

/** A validated setting change: the key and its value, null when cleared. */
public record ValidSetting(String key, BigDecimal value) {
}
