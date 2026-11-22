package net.officefloor.hq.app.template;

import java.math.BigDecimal;

/** A validated claim template (name and note trimmed) to save on a sheet by a user. */
public record TemplateChange(String sheetId, String user, String name, BigDecimal amount, String note) {
}
