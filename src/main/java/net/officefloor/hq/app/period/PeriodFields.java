package net.officefloor.hq.app.period;

import java.time.LocalDate;

/** A period once validated: a non-blank name and from on or before to; cap at least 1, or null for none. */
public record PeriodFields(String name, LocalDate from, LocalDate to, Integer cap) {
    public PeriodFields(String name, LocalDate from, LocalDate to) {
        this(name, from, to, null);
    }
}
