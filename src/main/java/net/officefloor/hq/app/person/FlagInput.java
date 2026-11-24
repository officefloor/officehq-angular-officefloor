package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A flag's checked request: its trimmed reason and its until-date. */
public record FlagInput(String reason, LocalDate until) {
}
