package net.officefloor.hq.app.grade;

import jakarta.validation.constraints.NotBlank;

/** Body of adding a grade: the signed-in user and the grade's code. */
public record GradeAddRequest(@NotBlank String user, String grade) {
}
