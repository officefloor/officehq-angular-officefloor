package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/** Body of a row's grade save: the signed-in user and the grade (one of the sheet's grades), recorded from the sheet's today. */
public record InlineGradeRequest(@NotBlank String user, String grade) {
}
