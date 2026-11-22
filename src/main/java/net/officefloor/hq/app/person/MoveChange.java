package net.officefloor.hq.app.person;

/** A validated move of a person one place up ({@code up} true) or down the list. */
public record MoveChange(String sheetId, String user, boolean up) {
}
