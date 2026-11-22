package net.officefloor.hq.app.sheet;

/** A loaded sheet as the screen receives it. {@code today} is ISO yyyy-MM-dd; {@code lastBatch} is the number of
 *  its last settle batch ("" when there has been none). */
public record SheetResponse(String id, String today, boolean archived, String lastBatch) {
    public static SheetResponse from(Sheet sheet, String lastBatch) {
        return new SheetResponse(sheet.id(), sheet.today().toString(), sheet.archived(), lastBatch);
    }
}
