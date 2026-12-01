package net.officefloor.hq.app.plan;

import jakarta.validation.constraints.NotBlank;

/** Body of pausing or resuming a plan: the signed-in user. */
public record PlanPauseRequest(@NotBlank String user) {
}
