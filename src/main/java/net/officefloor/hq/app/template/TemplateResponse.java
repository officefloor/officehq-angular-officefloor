package net.officefloor.hq.app.template;

/** A claim template as the screen sees it: amount with two decimals. */
public record TemplateResponse(String name, String amount, String note) {
}
