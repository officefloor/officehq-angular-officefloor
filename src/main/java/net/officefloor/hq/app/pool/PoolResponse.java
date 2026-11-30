package net.officefloor.hq.app.pool;

import java.util.List;

/**
 * A pool as the screen sees it: its members, the total of their shares (a retired member's share
 * counts as given, and a member whose dates do not include the sheet's today is left out) and whether
 * that total is exactly 100.00. A crew shows as a pool too (crew set): its lead and members at equal
 * shares, under a negative id; members cannot be added to it.
 */
public record PoolResponse(long id, String name, String totalShare, boolean balanced, List<Member> members,
        boolean crew) {

    public PoolResponse(long id, String name, String totalShare, boolean balanced, List<Member> members) {
        this(id, name, totalShare, balanced, members, false);
    }

    PoolResponse asCrew() {
        return new PoolResponse(id, name, totalShare, balanced, members, true);
    }

    /**
     * A member of a pool: the person (or, when memberPool is set, another pool: personId is then null
     * and name is the pool's name), their share, whether they are retired and their cut of the pool's
     * pot (two decimals; blank when the pool is unbalanced or has no pot, or the member is not current),
     * the membership's from- and to-dates (blank for none) and whether those dates include the sheet's
     * today.
     */
    public record Member(Long personId, String name, String share, boolean retired, String cut, Long memberPoolId,
            String from, String to, boolean current, List<PeriodCut> periods) {

        public Member(Long personId, String name, String share, boolean retired, String cut, Long memberPoolId,
                String from, String to, boolean current) {
            this(personId, name, share, retired, cut, memberPoolId, from, to, current, List.of());
        }

        Member withCut(String cut) {
            return new Member(personId, name, share, retired, cut, memberPoolId, from, to, current, periods);
        }

        Member withPeriods(List<PeriodCut> periods) {
            return new Member(personId, name, share, retired, cut, memberPoolId, from, to, current, periods);
        }
    }

    /**
     * The member's cut as it stood at the end of a period whose to-date is on or before the sheet's today
     * (the pool, its members, the pot and the holds as they were then, that day as the sheet's today);
     * blank when there was none. A closed (or soft-closed) period shows instead the cut fixed when it was
     * closed, whatever its to-date (blank for a member added since), until it is reopened.
     */
    public record PeriodCut(String period, String cut) {
    }
}
