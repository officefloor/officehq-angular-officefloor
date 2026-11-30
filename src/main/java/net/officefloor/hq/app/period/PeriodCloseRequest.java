package net.officefloor.hq.app.period;

import jakarta.validation.constraints.NotBlank;

/** Body of closing a period: the signed-in user. */
public record PeriodCloseRequest(@NotBlank String user) {
}
