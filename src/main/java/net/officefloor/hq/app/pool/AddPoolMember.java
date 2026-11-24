package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/pools/{name}/members: add a person, or another pool, to a pool with a share percent (two
 *  decimals, more than 0.00, at most 100.00); a person already in the pool is refused, as is a
 *  pool that is itself, already in a pool, contains this pool, or makes a chain more than three deep. Writes
 *  POOL_MEMBER_ADDED; returns the sheet's pools. */
public class AddPoolMember {

    private static final java.util.regex.Pattern SHARE = java.util.regex.Pattern.compile("\\d{1,3}(\\.\\d{1,2})?");

    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("name") String name,
            @RequestBody PoolMemberRequest request, SheetStore sheets, SettingsStore settings, PersonStore people,
            PoolStore store, Audit audit, ObjectResponse<List<Pool>> response) throws InvalidPoolException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String pool = name == null ? "" : name.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        PoolGuard.check(sheet, user, sheets, settings);
        Long poolId = store.find(sheet, pool);
        if (poolId == null) throw new InvalidPoolException("There is no pool " + pool + ".");
        String memberPool = request.pool() == null ? "" : request.pool().trim();
        Person person = null;
        Long memberId = null;
        if (!memberPool.isEmpty()) {
            memberId = store.find(sheet, memberPool);
            if (memberId == null) throw new InvalidPoolException("There is no pool " + memberPool + ".");
        } else {
            person = request.personId() == null ? null : people.find(sheet, request.personId());
            if (person == null) throw new InvalidPoolException("Choose a person or a pool.");
        }
        String text = request.share() == null ? "" : request.share().trim();
        if (!SHARE.matcher(text).matches())
            throw new InvalidPoolException("A share is a percent with at most two decimals.");
        BigDecimal share = new BigDecimal(text).setScale(2);
        if (share.signum() <= 0 || share.compareTo(new BigDecimal("100.00")) > 0)
            throw new InvalidPoolException("A share is more than 0.00 and at most 100.00.");
        String memberName;
        if (person != null) {
            if (!store.addMember(poolId, person.id(), share, user))
                throw new InvalidPoolException(person.name() + " is already in " + pool + ".");
            memberName = person.name();
        } else {
            store.addPoolMember(poolId, pool, memberId, memberPool, share, user);
            memberName = memberPool;
        }
        audit.change("POOL_MEMBER_ADDED", sheet, user, "pool=" + pool, "name=" + memberName,
                "share=" + share.toPlainString());
        response.send(store.list(sheet));
    }
}
