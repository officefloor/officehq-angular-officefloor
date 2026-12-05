package net.officefloor.hq.app.setting;

/** A cap once read and checked, in cents: a person's due-total is at most it; null: no cap. */
public record Cap(Long cents) {

    /** A due-total in cents held to the cap (n/a, null, stays n/a). */
    public static Long capped(Long due, Long cap) {
        if (due == null || cap == null) return due;
        return Long.valueOf(Math.min(due, cap));
    }
}
