package net.officefloor.hq.app.paste;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One pasted line, checked: the name trimmed, the amount to two decimals, the date (null: the sheet's today), the note, the
 * reference (null for none) given at the end of the note as " #<reference>". */
public record PasteLine(int line, String name, BigDecimal amount, LocalDate date, String note, String ref) {
}
