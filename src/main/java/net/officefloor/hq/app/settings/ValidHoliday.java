package net.officefloor.hq.app.settings;

/** A holiday to add that passed validation; date null when left blank (the sheet's today). */
public record ValidHoliday(String user, java.time.LocalDate date) {
}
