package net.officefloor.hq.app.template;

import java.math.BigDecimal;

/** A checked save of a claim template: who saves it, the sheet, the name (trimmed), amount and note. */
public record ValidTemplate(String user, String sheetId, String name, BigDecimal amount, String note) {
}
