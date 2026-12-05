package net.officefloor.hq.app.note;

/** A note as the screen shows it. */
public record NoteResponse(String addedOn, String addedBy, String text) {
    public static NoteResponse from(Note n) {
        return new NoteResponse(n.addedOn(), n.addedBy(), n.text());
    }
}
