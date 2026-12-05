package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;

/**
 * Audits a split: CLAIM_SPLIT naming the original with its remaining amount and into=<new number>, then
 * CLAIM_OPENED for the new claim (logged as opened); the new claim goes on.
 */
public class RecordClaimSplit {
    public Claim record(@Parameter ClaimSplit split, HttpServletRequest request, ClaimLog log,
            PersonRepository people, Audit audit) {
        String user = AuditLine.user(request);
        Claim part = split.part();
        ClaimAudit.record(audit, "CLAIM_SPLIT", split.original(), user, people,
                "into=" + (part.number() == null ? "" : part.number()));
        log.record(part, user);
        ClaimAudit.record(audit, "CLAIM_OPENED", part, user, people);
        return part;
    }
}
