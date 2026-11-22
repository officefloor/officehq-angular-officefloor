package net.officefloor.hq.app.period;

import java.time.LocalDate;

/** A validated rollover: the old fiscal year (its yyyy and dates) and the dates of the new one. */
public record Rollover(String sheetId, String user, String year, LocalDate oldFrom, LocalDate oldTo, LocalDate newFrom,
        LocalDate newTo) {
}
