package net.officefloor.hq.app.paste;

/** Body of a paste: lines of name,amount,date,note (date blank = sheet's today; the note may hold commas or be absent). */
public record PasteRequest(String text) {
}
