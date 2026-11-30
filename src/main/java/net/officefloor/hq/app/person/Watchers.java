package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;

/** Tells the users watching a person that one of their claims was settled, approved or re-settled. */
public final class Watchers {
    private Watchers() {
    }

    /**
     * Write one NOTIFY line per user watching the person, in the order they started watching. Called
     * after the claim's own audit line and before the rollup lines.
     */
    public static void notify(PersonRepository people, Audit audit, String sheetId, String user, long personId,
            String name, String number) {
        for (String watcher : people.watchers(sheetId, personId)) {
            audit.change("NOTIFY", sheetId, user, "user=" + watcher, "person=" + name,
                    "number=" + (number == null ? "n/a" : number));
        }
    }
}
