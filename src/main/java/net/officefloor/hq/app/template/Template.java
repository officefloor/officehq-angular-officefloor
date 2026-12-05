package net.officefloor.hq.app.template;

/** A claim template on a sheet: its name, its amount in cents and its note. */
public record Template(String sheetId, String name, long amountCents, String note) {
}
