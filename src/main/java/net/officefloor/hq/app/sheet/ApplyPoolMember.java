package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Adds a person of the sheet to one of its pools with a share and publishes the sheet. Refused for a pool or person
 * not on the sheet, or a person already in the pool. The sheet's row is locked first.
 */
public class ApplyPoolMember {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidPoolMember member,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidPoolException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        Long poolId = repository.poolId(id, member.pool());
        if (poolId == null) {
            throw new InvalidPoolException("No such pool on this sheet");
        }
        if (!repository.personExists(id, member.personId())) {
            throw new InvalidPoolException("No such person on this sheet");
        }
        if (repository.isPoolMember(poolId, member.personId())) {
            throw new InvalidPoolException("This person is already in the pool");
        }
        repository.addPoolMember(id, poolId, member.personId(), member.share());
        audit.poolMemberAdded(id, user, member.pool(), repository.personName(id, member.personId()),
                member.share().toPlainString());
        sheet.set(repository.find(id));
    }
}
