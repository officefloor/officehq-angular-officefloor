package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Add a person to a pool with a share percent (at most two decimals, more than 0.00 and at most 100.00). A person
 * already in the pool, an unknown pool or person, or a bad share is refused and nothing changes. Writes
 * POOL_MEMBER_ADDED pool= name= share=.
 */
public class AddPoolMember {

    private static final Pattern SHARE = Pattern.compile("\\d{1,3}(\\.\\d{1,2})?");

    public void add(@PathVariable("sheetId") String sheetId, @RequestBody PoolMemberRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        store.ensure(id);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String pool = request == null || request.pool() == null ? "" : request.pool().strip();
        if (pool.isEmpty() || !store.poolExists(id, pool)) {
            throw new InvalidSheetException("There is no such pool.");
        }
        if (request.personId() == null) {
            throw new InvalidSheetException("Choose a person.");
        }
        String person = store.findPersonName(id, request.personId());
        if (person == null) {
            throw new InvalidSheetException("There is no such person.");
        }
        String raw = request.share() == null ? "" : request.share().strip();
        if (!SHARE.matcher(raw).matches()) {
            throw new InvalidSheetException("The share must be a number with at most two decimals.");
        }
        BigDecimal share = new BigDecimal(raw).setScale(2);
        if (share.signum() <= 0 || share.compareTo(new BigDecimal("100.00")) > 0) {
            throw new InvalidSheetException("The share must be more than 0.00 and at most 100.00.");
        }
        if (!store.addPoolMember(id, pool, request.personId(), share)) {
            throw new InvalidSheetException(person + " is already in pool " + pool + ".");
        }
        audit.record(AuditLines.line("POOL_MEMBER_ADDED", id, user, "pool=" + pool, "name=" + person,
                "share=" + share.toPlainString()));
        sheet.set(SheetResponse.of(id, store));
    }
}
