package net.officefloor.hq.app.sheet;

/** A loaded sheet as the screen receives it. */
public record SheetResponse(String id) {
    public static SheetResponse from(Sheet sheet) {
        return new SheetResponse(sheet.id());
    }
}
