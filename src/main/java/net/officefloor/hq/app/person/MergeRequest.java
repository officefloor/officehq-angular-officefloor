package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/** Body of merging a person into another: the signed-in user and the id of the person merged into. */
public record MergeRequest(@NotBlank String user, Long intoId) {
}
