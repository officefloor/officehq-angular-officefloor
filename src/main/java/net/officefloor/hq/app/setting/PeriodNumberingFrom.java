package net.officefloor.hq.app.setting;

import java.time.LocalDate;

/** The period numbering from-date once read and checked; null for blank (off). */
public record PeriodNumberingFrom(LocalDate date) {
}
