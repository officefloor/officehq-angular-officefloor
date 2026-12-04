package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A flag once validated: its reason (trimmed, not blank) and until-date (null when blank: the sheet's today). */
public record FlagFields(String reason, LocalDate until) {
}
