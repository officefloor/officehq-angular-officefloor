package net.officefloor.hq.app.grade;

import jakarta.validation.constraints.NotBlank;

/** Body of merging a grade into another: the signed-in user, the grade merged away and the grade it goes into. */
public record GradeMergeRequest(@NotBlank String user, String from, String into) {
}
