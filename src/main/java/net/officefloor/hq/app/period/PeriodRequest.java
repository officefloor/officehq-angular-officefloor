package net.officefloor.hq.app.period;

import jakarta.validation.constraints.NotBlank;

/** Body of adding a period: the signed-in user, its name, and its from and to dates (yyyy-mm-dd). */
public record PeriodRequest(@NotBlank String user, String name, String from, String to) {
}
