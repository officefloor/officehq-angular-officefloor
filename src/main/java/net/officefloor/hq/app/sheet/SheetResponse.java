package net.officefloor.hq.app.sheet;

/**
 * The sheet as the screen sees it; today is yyyy-mm-dd; archived when it changes no more, and the
 * sheet's today on which it was archived (yyyy-mm-dd; null while not archived); and the number of its last
 * bulk-settle batch (0 when there has been none).
 */
public record SheetResponse(String id, String today, boolean archived, String archivedOn, int lastBatch) {

    /** The sheet as the store holds it now. */
    public static SheetResponse of(String id, SheetRepository repository) {
        java.time.LocalDate on = repository.archivedOn(id);
        return new SheetResponse(id, repository.today(id).toString(), repository.archived(id), on == null ? null : on.toString(),
                repository.lastBatch(id));
    }
}
