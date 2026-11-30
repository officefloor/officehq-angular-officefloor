package net.officefloor.hq.app.period;

import jakarta.validation.constraints.NotBlank;

/** Body of generating monthly periods: the signed-in user and the from and to dates (yyyy-mm-dd; blank is the sheet's today). */
public record PeriodGenerateRequest(@NotBlank String user, String from, String to) {
}
