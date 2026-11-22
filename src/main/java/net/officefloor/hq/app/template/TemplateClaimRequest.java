package net.officefloor.hq.app.template;

/** Request body to add a claim from a template: who is acting and the template's name. */
public record TemplateClaimRequest(String user, String template) {
}
