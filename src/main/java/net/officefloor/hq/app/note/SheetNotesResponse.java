package net.officefloor.hq.app.note;

import java.util.List;

/** The sheet's notes, newest first. */
public record SheetNotesResponse(List<SheetNote> notes) {
}
