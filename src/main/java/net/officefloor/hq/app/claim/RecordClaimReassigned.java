package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the claim just moved (CLAIM_REASSIGNED, naming its new person) with from=<old name> to=<new name>. */
public class RecordClaimReassigned {
    public Claim record(@Parameter Claim moved, @Val Claim before, HttpServletRequest request,
            PersonRepository people, Audit audit) {
        Person from = people.find(before.sheetId(), before.personId());
        Person to = people.find(moved.sheetId(), moved.personId());
        ClaimAudit.record(audit, "CLAIM_REASSIGNED", moved, AuditLine.user(request), people,
                "from=" + (from == null ? "" : from.name()), "to=" + (to == null ? "" : to.name()));
        return moved;
    }
}
