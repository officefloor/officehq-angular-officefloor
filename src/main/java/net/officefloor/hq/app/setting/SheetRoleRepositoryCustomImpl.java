package net.officefloor.hq.app.setting;

import jakarta.persistence.EntityManager;
import jakarta.persistence.FlushModeType;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.Optional;
import net.officefloor.hq.app.sheet.Sheet;

/** Looks up the sheet as the current transaction holds it (its today may have just changed) and its
 *  delegations without flushing pending writes, so a check never moves where a write fails. */
public class SheetRoleRepositoryCustomImpl implements SheetRoleRepositoryCustom {

    @PersistenceContext
    private EntityManager em;

    @Override
    public String roleOf(String sheetId, String user) {
        if (delegatorOf(sheetId, user).isPresent()) {
            return SheetRole.STEWARD;
        }
        List<String> assigned = em.createQuery(
                "select r.role from SheetRole r where r.sheetId = :sheetId and r.user = :user", String.class)
                .setParameter("sheetId", sheetId).setParameter("user", user)
                .setFlushMode(FlushModeType.COMMIT).getResultList();
        return assigned.isEmpty() ? SheetRole.CLERK : assigned.get(0);
    }

    @Override
    public Optional<String> delegatorOf(String sheetId, String user) {
        if (sheetId == null || user == null || user.isBlank()) {
            return Optional.empty();
        }
        Sheet sheet = em.find(Sheet.class, sheetId);
        if (sheet == null) {
            return Optional.empty();
        }
        List<String> delegators = em.createQuery("select d.delegator from Delegation d where d.sheetId = :sheetId"
                + " and d.user = :user and d.fromDate <= :today and d.toDate >= :today order by d.id desc", String.class)
                .setParameter("sheetId", sheetId).setParameter("user", user).setParameter("today", sheet.getToday())
                .setFlushMode(FlushModeType.COMMIT).getResultList();
        return delegators.stream().findFirst();
    }
}
