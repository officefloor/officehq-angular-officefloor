package net.officefloor.hq.app.plan;

import jakarta.validation.constraints.NotBlank;

/** Body of changing a plan's amount: the signed-in user and the new amount. */
public record PlanAmountRequest(@NotBlank String user, String amount) {
}
