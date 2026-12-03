package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.WatchStore;

/** The NOTIFY lines of a claim settled, approved or re-settled: one per user watching its person. */
final class Notify {
    private Notify() {
    }

    static void watchers(Audit audit, WatchStore watches, String sheet, String by, String person, Claim claim) {
        for (String watcher : watches.watchers(sheet, claim.personId())) {
            audit.record("NOTIFY sheet=" + sheet + " by=" + by + " user=" + watcher + " person=" + person
                    + " number=" + (claim.number() != null ? claim.number() : "n/a"));
        }
    }
}
