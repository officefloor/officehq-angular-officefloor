package net.officefloor.hq.app.sheet;

/** A hold on a person: its from-date and its to-date (yyyy-mm-dd; null = open-ended), both inclusive. */
public record HoldResponse(String from, String to) {
}
