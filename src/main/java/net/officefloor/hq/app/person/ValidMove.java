package net.officefloor.hq.app.person;

/** A checked move of a person: up (towards the top of the list) or down. */
public record ValidMove(String sheetId, String user, boolean up) {
}
