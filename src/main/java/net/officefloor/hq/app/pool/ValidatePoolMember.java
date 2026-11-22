package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Bind and validate a pool member: a pool and person of the sheet, the person not yet in it, and a good share; or a
 * pool of the sheet as the member, in no pool yet, not containing the pool, and keeping chains at most three deep.
 */
public class ValidatePoolMember {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PoolMemberRequest request,
            SettingsRepository settings, SheetRepository sheets, PoolRepository pools, Out<PoolMemberChange> out)
            throws InvalidPoolException {
        String id = PoolRules.sheet(sheetId, request == null ? null : request.user(), settings, sheets);
        String pool = request.pool() == null ? "" : request.pool().trim();
        if (!pool.isEmpty() && pools.crewExists(id, pool)) {
            throw new InvalidPoolException(pool + " is a crew: its lead and members are its pool's members");
        }
        if (pool.isEmpty() || !pools.exists(id, pool)) {
            throw new InvalidPoolException("There is no pool " + pool);
        }
        String memberPool = request.memberPool() == null ? "" : request.memberPool().trim();
        if (!memberPool.isEmpty()) {
            if (pools.crewExists(id, memberPool)) {
                throw new InvalidPoolException(memberPool + " is a crew and cannot be a member of a pool");
            }
            if (!pools.exists(id, memberPool)) {
                throw new InvalidPoolException("There is no pool " + memberPool);
            }
            BigDecimal share = PoolRules.share(request.share());
            LocalDate[] dates = PoolRules.dates(request.from(), request.to());
            PoolRules.nest(id, pool, memberPool, pools);
            out.set(new PoolMemberChange(id, request.user().trim(), pool, 0, memberPool, share, memberPool, dates[0], dates[1]));
            return;
        }
        long personId;
        try {
            personId = Long.parseLong(request.personId() == null ? "" : request.personId().trim());
        } catch (NumberFormatException e) {
            throw new InvalidPoolException("Choose a person");
        }
        String name = pools.personName(id, personId).orElseThrow(() -> new InvalidPoolException("Choose a person on the sheet"));
        BigDecimal share = PoolRules.share(request.share());
        LocalDate[] dates = PoolRules.dates(request.from(), request.to());
        if (pools.isMember(id, pool, personId)) {
            throw new InvalidPoolException(name + " is already in the pool");
        }
        out.set(new PoolMemberChange(id, request.user().trim(), pool, personId, name, share, null, dates[0], dates[1]));
    }
}
