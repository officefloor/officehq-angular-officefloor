package net.officefloor.hq.app.template;

/** A claim template to save: saving a name again replaces that template. */
public record TemplateRequest(String name, String amount, String note) {
}
