package net.officefloor.hq.app.settings;

/** A value of a dated setting recorded from a date (yyyy-mm-dd); value null: blank from then. */
public record DatedValue(String from, String value) {
}
