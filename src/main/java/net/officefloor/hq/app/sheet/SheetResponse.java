package net.officefloor.hq.app.sheet;

import java.util.List;

/** What a loaded sheet holds. Later features add their collections here. */
public record SheetResponse(String id, String today, List<PersonResponse> people) {

    /** The sheet as the store holds it now. */
    static SheetResponse of(String id, SheetStore store) {
        return new SheetResponse(id, store.today(id).toString(), store.people(id));
    }
}
