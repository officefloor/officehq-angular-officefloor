package net.officefloor.hq.app.pool;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyPoolMember {
    /** The most levels a chain of pools may have. */
    static final int MAX_DEPTH = 3;

    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidPoolMember request, SheetRepository sheets,
            PoolRepository pools, PersonRepository people, Audit audit, Out<PoolsResponse> out)
            throws SheetNotFoundException, InvalidPoolException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long poolId = pools.find(id, request.pool())
                .orElseThrow(() -> new InvalidPoolException("The sheet has no pool named " + request.pool() + "."));
        String poolName = pools.list(id).stream().filter(p -> p.name().equalsIgnoreCase(request.pool()))
                .map(PoolResponse::name).findFirst().orElse(request.pool());
        String memberName;
        if (request.memberPool() != null) {
            memberName = addPool(id, poolId, poolName, request, pools);
        } else {
            PersonResponse person = people.list(id).stream().filter(p -> p.id() == request.personId()).findFirst()
                    .orElseThrow(() -> new InvalidPoolException("The person is not on the sheet."));
            if (pools.isMember(id, poolId, person.id())) {
                throw new InvalidPoolException(person.name() + " is already in the pool.");
            }
            pools.addMember(id, poolId, person.id(), request.share(), request.from(), request.to());
            memberName = person.name();
        }
        List<String> fields = new ArrayList<>(List.of("pool=" + poolName, "name=" + memberName,
                "share=" + request.share().toPlainString()));
        if (request.from() != null) {
            fields.add("from=" + request.from());
        }
        if (request.to() != null) {
            fields.add("to=" + request.to());
        }
        audit.change("POOL_MEMBER_ADDED", id, request.user(), fields.toArray(String[]::new));
        out.set(new PoolsResponse(pools.list(id)));
    }

    /**
     * Add another pool as a member: refused when it is the pool itself, already a member of a pool, would make the
     * pool contain itself through a chain, or would make a chain of pools more than three deep.
     */
    private static String addPool(String sheetId, long poolId, String poolName, ValidPoolMember request,
            PoolRepository pools) throws InvalidPoolException {
        long memberId = pools.find(sheetId, request.memberPool())
                .orElseThrow(() -> new InvalidPoolException("The sheet has no pool named " + request.memberPool() + "."));
        String memberName = pools.list(sheetId).stream()
                .filter(p -> p.name().equalsIgnoreCase(request.memberPool())).map(PoolResponse::name).findFirst()
                .orElse(request.memberPool());
        if (memberId == poolId) {
            throw new InvalidPoolException("A pool cannot be a member of itself.");
        }
        Map<Long, Long> parents = pools.parents(sheetId);
        // the pool would contain itself when the member pool is above it in its chain
        for (Long up = parents.get(poolId); up != null; up = parents.get(up)) {
            if (up == memberId) {
                throw new InvalidPoolException(poolName + " cannot contain itself through " + memberName + ".");
            }
            if (up == poolId) {
                break;
            }
        }
        if (parents.containsKey(memberId)) {
            throw new InvalidPoolException(memberName + " is already a member of a pool.");
        }
        int above = 1;
        for (Long up = parents.get(poolId); up != null && above <= MAX_DEPTH; up = parents.get(up)) {
            above++;
        }
        if (above + height(memberId, parents) > MAX_DEPTH) {
            throw new InvalidPoolException("A chain of pools is at most " + MAX_DEPTH + " deep.");
        }
        pools.addPoolMember(sheetId, poolId, memberId, request.share(), request.from(), request.to());
        return memberName;
    }

    /** How many levels of pools a pool heads: 1 for a pool with no pool members. */
    private static int height(long poolId, Map<Long, Long> parents) {
        int most = 0;
        for (Map.Entry<Long, Long> e : parents.entrySet()) {
            if (e.getValue() == poolId) {
                most = Math.max(most, height(e.getKey(), parents));
            }
        }
        return most + 1;
    }
}
