package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A validated plan to add. */
/** Either {@code every} (days) or {@code day} (of the month, 1 to 31) is set, the other null; {@code sheet} is the
 *  descendant sheet its claims go to (null: none, not yet checked as a descendant). */
public record ValidPlan(BigDecimal amount, LocalDate start, Integer every, Integer day, LocalDate end, String sheet) {
}
