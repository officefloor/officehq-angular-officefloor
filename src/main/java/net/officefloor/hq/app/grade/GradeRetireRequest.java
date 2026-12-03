package net.officefloor.hq.app.grade;

import jakarta.validation.constraints.NotBlank;

/** Body of retiring a grade: the signed-in user and the grade. */
public record GradeRetireRequest(@NotBlank String user, String grade) {
}
