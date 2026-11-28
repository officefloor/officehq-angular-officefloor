package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Add a person on the sheet to a pool with a share percent (two decimals, more than 0.00 and at most
 * 100.00), or another pool on the sheet with a share the same way. A person already in the pool, a
 * pool already in a pool, a pool that would contain itself through any chain, a chain of pools more
 * than three deep, or a bad share, is refused; a refusal writes nothing.
 */
public class AddPoolMember {
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("poolId") String poolId,
            @RequestBody PoolMemberRequest request, SheetRepository sheets, SettingRepository settings,
            PersonRepository people, PoolRepository pools, Audit audit,
            ObjectResponse<List<PoolResponse>> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        settings.refuseViewer(id, by);
        long pid;
        try {
            pid = Long.parseLong(poolId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such pool.");
        }
        String pool = pools.name(id, pid);
        if (pool == null) throw new InvalidSheetException("No such pool.");
        if (request.poolId() != null) {
            addPool(id, by, pid, pool, request, pools, audit);
            response.send(pools.list(id));
            return;
        }
        if (request.personId() == null) throw new InvalidSheetException("Choose a person.");
        PersonResponse person = people.find(id, request.personId());
        if (person == null) throw new InvalidSheetException("No such person on this sheet.");
        BigDecimal share = share(request.share());
        if (pools.isMember(id, pid, person.id()))
            throw new InvalidSheetException(person.name() + " is already in pool " + pool + ".");
        pools.addMember(id, pid, person.id(), share);
        audit.record("POOL_MEMBER_ADDED sheet=" + id + " by=" + by + " pool=" + pool + " name=" + person.name()
                + " share=" + share.toPlainString());
        response.send(pools.list(id));
    }

    /** Pools in a chain: the deepest a chain of pools (one inside the next) may go. */
    private static final int MAX_DEPTH = 3;

    private static void addPool(String id, String by, long pid, String pool, PoolMemberRequest request,
            PoolRepository pools, Audit audit) throws InvalidSheetException {
        long child = request.poolId();
        String name = pools.name(id, child);
        if (name == null) throw new InvalidSheetException("No such pool.");
        BigDecimal share = share(request.share());
        if (child == pid) throw new InvalidSheetException("A pool cannot be a member of itself.");
        if (pools.parent(id, child) != null)
            throw new InvalidSheetException("Pool " + name + " is already a member of a pool.");
        int above = 1;
        for (Long p = pools.parent(id, pid); p != null; p = pools.parent(id, p)) {
            if (p == child)
                throw new InvalidSheetException("Pool " + pool + " is inside pool " + name + ": it cannot contain it.");
            if (++above > MAX_DEPTH + 1) break;
        }
        if (above + height(id, child, pools, 0) > MAX_DEPTH)
            throw new InvalidSheetException("A chain of pools is at most " + MAX_DEPTH + " deep.");
        pools.addPoolMember(id, pid, child, share);
        audit.record("POOL_MEMBER_ADDED sheet=" + id + " by=" + by + " pool=" + pool + " name=" + name
                + " share=" + share.toPlainString());
    }

    /** How many pools deep the chain under this pool goes (1 when it holds no pools). */
    private static int height(String id, long poolId, PoolRepository pools, int guard) {
        if (guard > MAX_DEPTH) return guard;
        int h = 0;
        for (long c : pools.children(id, poolId)) h = Math.max(h, height(id, c, pools, guard + 1));
        return h + 1;
    }

    private static BigDecimal share(String text) throws InvalidSheetException {
        String s = text == null ? "" : text.trim();
        if (!s.matches("\\d{1,3}(\\.\\d{1,2})?"))
            throw new InvalidSheetException("Enter the share as a percent with at most two decimals.");
        BigDecimal share = new BigDecimal(s).setScale(2);
        if (share.signum() <= 0 || share.compareTo(HUNDRED) > 0)
            throw new InvalidSheetException("The share must be more than 0.00 and at most 100.00.");
        return share;
    }
}
