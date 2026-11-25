package net.officefloor.hq.app.claim;

/** The number of a sheet's last settle batch; null when there has been none. */
public record SettleBatch(Integer batch) implements java.io.Serializable {
}
