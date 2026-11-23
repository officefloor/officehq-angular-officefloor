package net.officefloor.hq.app.statement;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Cancel the person's last statement: remove it and unbind the claims it bound (live again). A
 *  figure bound by a statement before it is not restored. Only a steward cancels; a person with no
 *  statement is refused, and nothing is written. */
public class CancelStatement {

    public void cancel(@Val Sheet sheet, @Val Person person, ClaimRepository claims, StatementRepository statements,
            SheetRoleRepository roles, HttpServletRequest http, Out<Statement> statementOut)
            throws StatementRefusedException {
        if (!SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), Audit.user(http)))) {
            throw new StatementRefusedException("Only a steward can cancel a statement.");
        }
        Statement last = statements.findFirstBySheetIdAndPersonIdOrderByIdDesc(sheet.getId(), person.getId())
                .orElseThrow(() -> new StatementRefusedException(person.getName() + " has no statement to cancel."));
        List<Claim> theirs = claims.findBySheetIdAndPersonIdOrderByIdDesc(sheet.getId(), person.getId());
        for (Claim claim : theirs) {
            if (claim.isStated()) {
                claim.unbind();
            }
        }
        claims.saveAll(theirs);
        statements.delete(last);
        statementOut.set(last);
    }
}
