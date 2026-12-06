package net.officefloor.hq.app.setting;

/** A cap once read and checked, in cents: a person's due-total plus their cut total is at most it; null: no cap. */
public record Cap(Long cents) {

    /** A due-total in cents held to the cap (n/a, null, stays n/a). */
    public static Long capped(Long due, Long cap) {
        if (due == null || cap == null) return due;
        return Long.valueOf(Math.min(due, cap));
    }

    /** The cap less a person's cut total (the cap covers their due-total plus their cuts), not below 0; null: no cap. */
    public static Long less(Long cap, long cut) {
        if (cap == null) return null;
        return Long.valueOf(Math.max(0, cap - cut));
    }
}
