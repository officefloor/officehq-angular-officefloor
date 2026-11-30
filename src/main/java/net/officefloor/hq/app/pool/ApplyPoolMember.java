package net.officefloor.hq.app.pool;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyPoolMember {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidPoolMember request, SheetRepository sheets,
            PoolRepository pools, PersonRepository people, Audit audit, Out<PoolsResponse> out)
            throws SheetNotFoundException, InvalidPoolException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long poolId = pools.find(id, request.pool())
                .orElseThrow(() -> new InvalidPoolException("The sheet has no pool named " + request.pool() + "."));
        PersonResponse person = people.list(id).stream().filter(p -> p.id() == request.personId()).findFirst()
                .orElseThrow(() -> new InvalidPoolException("The person is not on the sheet."));
        if (pools.isMember(id, poolId, person.id())) {
            throw new InvalidPoolException(person.name() + " is already in the pool.");
        }
        pools.addMember(id, poolId, person.id(), request.share());
        String poolName = pools.list(id).stream().filter(p -> p.name().equalsIgnoreCase(request.pool()))
                .map(PoolResponse::name).findFirst().orElse(request.pool());
        audit.change("POOL_MEMBER_ADDED", id, request.user(), "pool=" + poolName, "name=" + person.name(),
                "share=" + request.share().toPlainString());
        out.set(new PoolsResponse(pools.list(id)));
    }
}
