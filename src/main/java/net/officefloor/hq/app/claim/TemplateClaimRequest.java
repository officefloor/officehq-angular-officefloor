package net.officefloor.hq.app.claim;

/** Body of an add of a claim from a template: the signed-in user and the template's name. */
public record TemplateClaimRequest(String user, String template) {
}
