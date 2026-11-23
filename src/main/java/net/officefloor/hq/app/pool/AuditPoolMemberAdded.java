package net.officefloor.hq.app.pool;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the added pool member in the audit file (once it is written). */
public class AuditPoolMemberAdded {

    public void audit(@Val AddedPoolMember member, @Val Sheet sheet, HttpServletRequest http, Audit audit) {
        java.util.List<String> fields = new java.util.ArrayList<>(java.util.List.of("pool=" + member.pool(),
                "name=" + member.name(), "share=" + member.share().setScale(2).toPlainString()));
        if (member.from() != null) {
            fields.add("from=" + member.from());
        }
        if (member.to() != null) {
            fields.add("to=" + member.to());
        }
        audit.change("POOL_MEMBER_ADDED", sheet.getId(), Audit.user(http), fields.toArray(String[]::new));
    }
}
