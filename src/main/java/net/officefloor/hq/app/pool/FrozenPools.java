package net.officefloor.hq.app.pool;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * The pools as they stood when a period was closed or soft-closed, so each member's cut for it is fixed: the sheet's
 * today then (yyyy-mm-dd), the pot then with two decimals ("" for none), the pools and their members then, and the
 * ids of the people retired then and of those with a hold covering that day.
 */
public record FrozenPools(String day, String pot, List<PoolResponse> pools, List<String> retired, List<String> held)
        implements Serializable {

    /** This as bytes to store. */
    public byte[] toBytes() {
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(this);
            out.flush();
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The frozen pools stored as these bytes; null for none. */
    public static FrozenPools fromBytes(byte[] data) {
        if (data == null) return null;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(data))) {
            return (FrozenPools) in.readObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
