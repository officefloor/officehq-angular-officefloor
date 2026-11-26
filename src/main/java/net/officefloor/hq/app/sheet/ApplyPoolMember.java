package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Adds a person, or another pool, of the sheet to one of its pools with a share and publishes the sheet. Refused for a
 * pool or person not on the sheet, or a person already in the pool; for a member pool, refused when it is the pool
 * itself, is already a member of a pool, already contains the pool through some chain, or would make a chain of pools
 * more than {@value #MAX_DEPTH} deep. The sheet's row is locked first.
 */
public class ApplyPoolMember {

    /** The most pools in a chain, the outermost included. */
    static final int MAX_DEPTH = 3;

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
        String name;
        if (member.memberPool() != null) {
            Long inner = repository.poolId(id, member.memberPool());
            if (inner == null) {
                throw new InvalidPoolException("No such pool on this sheet: " + member.memberPool());
            }
            if (inner.equals(poolId)) {
                throw new InvalidPoolException("A pool cannot be a member of itself");
            }
            if (repository.parentPool(inner) != null) {
                throw new InvalidPoolException(member.memberPool() + " is already a member of a pool");
            }
            int above = 0;
            for (Long p = poolId; p != null; p = repository.parentPool(p)) {
                if (p.equals(inner)) {
                    throw new InvalidPoolException(member.memberPool() + " already contains " + member.pool());
                }
                above++;
            }
            if (above + repository.poolDepth(inner) > MAX_DEPTH) {
                throw new InvalidPoolException("A chain of pools is at most " + MAX_DEPTH + " deep");
            }
            repository.addPoolPoolMember(id, poolId, inner, member.share(), member.from(), member.to());
            name = member.memberPool();
        } else {
            if (!repository.personExists(id, member.personId())) {
                throw new InvalidPoolException("No such person on this sheet");
            }
            if (repository.isPoolMember(poolId, member.personId())) {
                throw new InvalidPoolException("This person is already in the pool");
            }
            repository.addPoolMember(id, poolId, member.personId(), member.share(), member.from(), member.to());
            name = repository.personName(id, member.personId());
        }
        audit.poolMemberAdded(id, user, member.pool(), name, member.share().toPlainString(),
                member.from(), member.to());
        sheet.set(repository.find(id));
    }
}
