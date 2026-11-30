package net.officefloor.hq.app.rate;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of setting a grade's rate: the signed-in user, the percent (up to two decimals) and the
 * optional from-date (yyyy-mm-dd; blank or absent means from the beginning of time), and the optional to-date it applies through.
 */
public record RateRequest(@NotBlank String user, String rate, String from, String to) {
}
