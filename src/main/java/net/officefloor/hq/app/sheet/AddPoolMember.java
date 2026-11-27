package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Add a person, or another pool (memberPool), to a pool with a share percent (at most two decimals, more than 0.00 and at most 100.00). A person
 * already in the pool, an unknown pool or person, or a bad share is refused and nothing changes. Writes
 * POOL_MEMBER_ADDED pool= name= share=. A pool already a member of a pool, one that would contain itself through a
 * chain, or a chain of pools more than three deep is refused. The membership may run from a date and to a date (optional;
 * a to-date before the from-date is refused); POOL_MEMBER_ADDED then ends with from= and to= for those given.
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
        String raw = request.share() == null ? "" : request.share().strip();
        LocalDate from = date(request.from(), "from");
        LocalDate to = date(request.to(), "to");
        if (from != null && to != null && to.isBefore(from)) {
            throw new InvalidSheetException("The to-date cannot be before the from-date.");
        }
        String child = request.memberPool() == null ? "" : request.memberPool().strip();
        if (!child.isEmpty()) {
            if (!store.poolExists(id, child) && store.crewLead(id, child) == null) {
                throw new InvalidSheetException("There is no such pool.");
            }
            BigDecimal share = share(raw);
            String refused = store.refusePoolMember(id, pool, child);
            if (refused != null) {
                throw new InvalidSheetException(refused);
            }
            Rollup before = Rollup.of(id, store); // with a cap, the cuts move the due-totals
            store.addPoolSub(id, pool, child, share, from, to);
            audit.record(AuditLines.line("POOL_MEMBER_ADDED", id, user, "pool=" + pool, "name=" + child,
                    "share=" + share.toPlainString(), from == null ? null : "from=" + from,
                to == null ? null : "to=" + to));
            sheet.set(Rollup.record(before, id, user, store, audit));
            return;
        }
        if (request.personId() == null) {
            throw new InvalidSheetException("Choose a person.");
        }
        String person = store.findPersonName(id, request.personId());
        if (person == null) {
            throw new InvalidSheetException("There is no such person.");
        }
        BigDecimal share = share(raw);
        Rollup before = Rollup.of(id, store); // with a cap, the cuts move the due-totals
        if (!store.addPoolMember(id, pool, request.personId(), share, from, to)) {
            throw new InvalidSheetException(person + " is already in pool " + pool + ".");
        }
        audit.record(AuditLines.line("POOL_MEMBER_ADDED", id, user, "pool=" + pool, "name=" + person,
                "share=" + share.toPlainString(), from == null ? null : "from=" + from,
                to == null ? null : "to=" + to));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }

    private static LocalDate date(String value, String which) throws InvalidSheetException {
        String text = value == null ? "" : value.strip();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The " + which + "-date must be a date (yyyy-mm-dd).");
        }
    }

    private static BigDecimal share(String raw) throws InvalidSheetException {
        if (!SHARE.matcher(raw).matches()) {
            throw new InvalidSheetException("The share must be a number with at most two decimals.");
        }
        BigDecimal share = new BigDecimal(raw).setScale(2);
        if (share.signum() <= 0 || share.compareTo(new BigDecimal("100.00")) > 0) {
            throw new InvalidSheetException("The share must be more than 0.00 and at most 100.00.");
        }
        return share;
    }
}
