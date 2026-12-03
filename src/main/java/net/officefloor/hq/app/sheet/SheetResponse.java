package net.officefloor.hq.app.sheet;

/**
 * A sheet as the screen sees it: its id, its today (yyyy-mm-dd), whether it is archived and the number of
 * its last settle batch (null when there has been none) and its parent sheet id (null when none).
 */
public record SheetResponse(String id, String today, boolean archived, Integer lastBatch, String parent) {

    /** The sheet as the store holds it now. */
    public static SheetResponse of(String id, SheetStore store) {
        int last = store.lastBatch(id);
        return new SheetResponse(id, store.today(id).toString(), store.archived(id), last == 0 ? null : last,
                net.officefloor.hq.app.settings.SettingsStore.parentOf(store.jdbc(), id));
    }
}
