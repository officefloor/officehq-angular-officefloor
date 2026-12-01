package net.officefloor.hq.app.period;

import jakarta.validation.constraints.NotBlank;

/** Body of rolling a fiscal year over: the signed-in user and the fiscal year to roll over (yyyy). */
public record RolloverRequest(@NotBlank String user, String year) {
}
