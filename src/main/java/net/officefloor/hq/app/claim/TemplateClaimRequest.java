package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;

/** Body of adding a claim from a template: the signed-in user and the template's name. */
public record TemplateClaimRequest(@NotBlank String user, String template) {
}
