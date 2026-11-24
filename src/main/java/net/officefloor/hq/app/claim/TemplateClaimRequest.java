package net.officefloor.hq.app.claim;

/** Add a claim from a template: the template's name, by the signed-in user. */
public record TemplateClaimRequest(String template, String user) {
}
