package net.officefloor.hq.app.template;

/** Request body to save a claim template: who is acting, its name, amount and note. */
public record TemplateRequest(String user, String name, String amount, String note) {
}
