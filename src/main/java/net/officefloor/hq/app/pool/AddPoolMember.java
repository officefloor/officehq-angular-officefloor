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
 * 100.00). A person already in the pool, or a bad share, is refused; a refusal writes nothing.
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
