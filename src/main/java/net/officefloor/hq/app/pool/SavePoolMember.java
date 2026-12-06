package net.officefloor.hq.app.pool;

import java.util.ArrayList;
import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Adds the member to the pool and audits it (POOL_MEMBER_ADDED, with from= and to= at the end when given); refuses (writing nothing) a person already in it. */
public class SavePoolMember {
    public Sheet save(@Val ValidPoolMember member, @Val Sheet sheet, PoolRepository repository,
            HttpServletRequest request, Audit audit) throws InvalidPoolException {
        String name = repository.addMember(sheet.id(), member);
        List<String> fields = new ArrayList<>(List.of("pool=" + member.pool(), "name=" + name,
                "share=" + PoolResponse.percent(member.shareCents())));
        if (member.from() != null) fields.add("from=" + member.from());
        if (member.to() != null) fields.add("to=" + member.to());
        audit.record(AuditLine.of("POOL_MEMBER_ADDED", sheet.id(), AuditLine.user(request), fields.toArray(String[]::new)));
        return sheet;
    }
}
