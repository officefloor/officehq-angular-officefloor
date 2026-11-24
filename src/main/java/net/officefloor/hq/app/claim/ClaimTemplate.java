package net.officefloor.hq.app.claim;

/** A claim template on a sheet: its name, amount (two decimals) and note. */
public record ClaimTemplate(String name, String amount, String note) {
}
