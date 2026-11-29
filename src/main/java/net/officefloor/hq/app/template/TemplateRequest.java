package net.officefloor.hq.app.template;

/** Body of a save of a claim template: the signed-in user, the template's name, amount and note as typed. */
public record TemplateRequest(String user, String name, String amount, String note) {
}
