package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.WatchRepository;

/** Writes one NOTIFY user= person= number= per user watching the claim's person, in the order they started watching. */
final class WatcherNotices {
    private WatcherNotices() {
    }

    static void notify(Audit audit, WatchRepository watches, PersonRepository people, Claim claim, String user) {
        Person person = people.find(claim.sheetId(), claim.personId());
        String name = person == null ? "" : person.name();
        for (String watcher : watches.watchers(claim.personId())) {
            audit.record(AuditLine.of("NOTIFY", claim.sheetId(), user, "user=" + watcher, "person=" + name,
                    "number=" + (claim.number() == null ? "" : claim.number())));
        }
    }
}
