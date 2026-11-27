package net.officefloor.hq.app.sheet;

/** A claim template on the sheet: its name, amount (two decimals) and note. */
public record TemplateResponse(String name, String amount, String note) {
}
