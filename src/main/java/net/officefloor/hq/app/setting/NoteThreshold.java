package net.officefloor.hq.app.setting;

/** A note threshold once read and checked, in cents: a claim whose due is above it cannot be opened with an empty note; null: none. */
public record NoteThreshold(Long cents) {
}
