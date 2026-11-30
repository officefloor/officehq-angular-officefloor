package net.officefloor.hq.app.settings;

/** A claim template as the screen shows it: its name, its amount (two decimals) and its note. */
public record TemplateResponse(String name, String amount, String note) {
}
