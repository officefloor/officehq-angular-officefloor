package net.officefloor.hq.app.sheet;

/** The sheet as the screen sees it; today is yyyy-mm-dd; archived when it changes no more. */
public record SheetResponse(String id, String today, boolean archived) {
}
