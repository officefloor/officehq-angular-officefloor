package net.officefloor.hq.app.template;

/** Body of saving a claim template: name (trimmed, required), amount (by the claim form's rules), note. */
public record TemplateRequest(String name, String amount, String note) {
}
