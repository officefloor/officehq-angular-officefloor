package net.officefloor.hq.app.rate;

import jakarta.validation.constraints.NotBlank;

/** Body of setting a grade's rate: the signed-in user and the percent (up to two decimals). */
public record RateRequest(@NotBlank String user, String rate) {
}
