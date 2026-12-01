package net.officefloor.hq.app.rate;

import jakarta.validation.constraints.NotBlank;

/** Body of a rate import: the signed-in user and the pasted lines, each grade,rate[,from[,to]]. */
public record RateImportRequest(@NotBlank String user, String text) {
}
