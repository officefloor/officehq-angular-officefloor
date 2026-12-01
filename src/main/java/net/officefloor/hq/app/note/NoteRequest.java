package net.officefloor.hq.app.note;

import jakarta.validation.constraints.NotBlank;

/** Body of adding a note: the signed-in user and the note's text. */
public record NoteRequest(@NotBlank String user, String text) {
}
