package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.WatchRepository;

/** One NOTIFY line per user watching the claim's person, in the order they started watching. */
final class Notify {
    private Notify() {
    }

    static void watchers(String user, Person person, Claim claim, WatchRepository watches, Audit audit) {
        for (String watcher : watches.watchers(person.id())) {
            audit.record("NOTIFY sheet=" + claim.sheetId() + " by=" + user + " user=" + watcher
                    + " person=" + person.name() + " number=" + claim.number());
        }
    }
}
