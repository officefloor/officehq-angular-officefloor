package net.officefloor.hq.app.rate;

import jakarta.validation.constraints.NotBlank;

/** Body of withdrawing a rate's newest version: the signed-in user, the grade and the from-date (blank or absent: from the start). */
public record RateWithdrawRequest(@NotBlank String user, String grade, String from) {
}
