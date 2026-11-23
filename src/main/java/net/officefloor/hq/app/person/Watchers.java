package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;

/** Tell a person's watchers of a change to one of their claims. */
public final class Watchers {

    private Watchers() {
    }

    /** Write one NOTIFY line per user watching the person, in the order they started watching. */
    public static void notify(Long personId, String personName, String number, Sheet sheet,
            PersonWatchRepository watches, Audit audit, String user) {
        for (PersonWatch w : watches.findByPersonIdOrderByIdAsc(personId)) {
            audit.change("NOTIFY", sheet.getId(), user, "user=" + w.getUser(), "person=" + personName,
                    "number=" + (number == null ? "" : number));
        }
    }
}
