package net.officefloor.hq.app.pool;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Adds the member to the pool and audits it (POOL_MEMBER_ADDED); refuses (writing nothing) a person already in it. */
public class SavePoolMember {
    public void save(@Val ValidPoolMember member, @Val Sheet sheet, PoolRepository repository,
            HttpServletRequest request, Audit audit) throws InvalidPoolException {
        String name = repository.addMember(sheet.id(), member);
        audit.record(AuditLine.of("POOL_MEMBER_ADDED", sheet.id(), AuditLine.user(request), "pool=" + member.pool(),
                "name=" + name, "share=" + PoolResponse.percent(member.shareCents())));
    }
}
