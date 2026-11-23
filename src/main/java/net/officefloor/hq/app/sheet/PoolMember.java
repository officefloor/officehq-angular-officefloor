package net.officefloor.hq.app.sheet;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.time.LocalDate;

/** A member of a pool: a person on the sheet or another pool of the sheet (by name), its share percent (two decimals) and their place in
 *  the order members were added. */
@Embeddable
public class PoolMember {

    @Column(name = "pool_name", nullable = false)
    private String pool;

    @Column(name = "person_id")
    private Long personId;

    @Column(name = "member_pool")
    private String memberPool;

    @Column(name = "share", nullable = false, precision = 5, scale = 2)
    private BigDecimal share;

    @Column(name = "seq", nullable = false)
    private int seq;

    /** The first day of the membership (inclusive), or null when open. */
    @Column(name = "from_date")
    private LocalDate from;

    /** The last day of the membership (inclusive), or null when open. */
    @Column(name = "to_date")
    private LocalDate to;

    protected PoolMember() {
    }

    public PoolMember(String pool, Long personId, BigDecimal share, int seq) {
        this.pool = pool;
        this.personId = personId;
        this.share = share;
        this.seq = seq;
    }

    /** A member that is the pool named {@code memberPool}. */
    public static PoolMember ofPool(String pool, String memberPool, BigDecimal share, int seq) {
        PoolMember m = new PoolMember(pool, null, share, seq);
        m.memberPool = memberPool;
        return m;
    }

    /** This member with the dates {@code from} and {@code to} (either null: open). */
    public PoolMember dated(LocalDate from, LocalDate to) {
        this.from = from;
        this.to = to;
        return this;
    }

    public LocalDate getFrom() {
        return from;
    }

    public LocalDate getTo() {
        return to;
    }

    /** Whether the membership's dates include {@code date} (a null date: always). */
    public boolean activeOn(LocalDate date) {
        if (date == null) {
            return true;
        }
        return (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to));
    }

    /** The name of the pool that is this member, or null when the member is a person. */
    public String getMemberPool() {
        return memberPool;
    }

    public String getPool() {
        return pool;
    }

    public Long getPersonId() {
        return personId;
    }

    public BigDecimal getShare() {
        return share;
    }

    public int getSeq() {
        return seq;
    }
}
