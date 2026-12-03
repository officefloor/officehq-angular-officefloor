package net.officefloor.hq.app.plan;

import jakarta.validation.constraints.NotBlank;

/** Body of adding a plan: the signed-in user, the amount, the start (blank: the sheet's today), every N days or a day of the month, the end, and a descendant sheet to generate on (blank: none). */
public record PlanRequest(@NotBlank String user, String amount, String start, String every, String day, String end, String sheet) {
}
