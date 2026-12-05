package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the share just given (CLAIM_SHARED, naming the claim, then with=<person> share=<share>); the claim goes on. */
public class RecordClaimShared {
    public Claim record(@Parameter Claim claim, @Val ValidShare share, HttpServletRequest request,
            PersonRepository people, Audit audit) {
        Person holder = people.find(claim.sheetId(), share.personId());
        ClaimAudit.record(audit, "CLAIM_SHARED", claim, AuditLine.user(request), people,
                "with=" + (holder == null ? "" : holder.name()), "share=" + Claim.money(share.shareBp()));
        return claim;
    }
}
