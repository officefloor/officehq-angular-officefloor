package net.officefloor.hq.app.settings;

import jakarta.validation.constraints.NotBlank;

/** Body of saving a claim template: the signed-in user, the template's name, amount and note. */
public record TemplateRequest(@NotBlank String user, String name, String amount, String note) {
}
