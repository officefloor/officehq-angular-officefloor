package net.officefloor.hq.app.plan;

import jakarta.validation.constraints.NotBlank;

/** Body of generating the plans' claims: the signed-in user. */
public record PlanGenerateRequest(@NotBlank String user) {
}
