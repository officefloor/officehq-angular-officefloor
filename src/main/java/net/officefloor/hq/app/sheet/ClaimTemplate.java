package net.officefloor.hq.app.sheet;

/** A claim template of a sheet, as sent to the screen: its name, amount (two decimals) and note. */
public record ClaimTemplate(String name, String amount, String note) {
}
