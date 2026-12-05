package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the claim just settled as RecordClaimSettled does; settled as of a date, CLAIM_SETTLED ends with on=<date>. */
public class RecordClaimSettledOn {
    public Claim record(@Parameter Claim claim, @Val SettleOn on, HttpServletRequest request, ClaimLog log,
            PersonRepository people, Audit audit, WatchRepository watches) {
        return RecordClaimSettled.record(claim, on.date(), request, log, people, audit, watches);
    }
}
