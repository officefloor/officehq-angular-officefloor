package net.officefloor.hq.app.template;

import java.math.BigDecimal;

/** A claim template of a sheet: its name, amount and note. */
public record ClaimTemplate(String name, BigDecimal amount, String note) {
}
