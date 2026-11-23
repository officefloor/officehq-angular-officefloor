package net.officefloor.hq.app.history;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.stereotype.Component;

/**
 * Which schema the store is read from on this thread: the live one, or a sheet's past copy while a request is served
 * as of a date ({@link AsOfViews}). Every connection handed out is pointed at it.
 */
@Component
public class AsOfSchema implements BeanPostProcessor {

    /** The store as it is now. */
    public static final String LIVE = "PUBLIC";

    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private static final ThreadLocal<java.util.Map<String, String>> ANCESTORS = new ThreadLocal<>();

    /** Whether this thread's reads are served from a preview of the live store (a preview date as today). */
    private static final ThreadLocal<Boolean> PREVIEW = new ThreadLocal<>();

    /**
     * Serve this thread's reads from the preview schema (null: the live store): the live store with a preview date as
     * every sheet's today. Not an as-of read: the parent sheets' rates are read live.
     */
    public static void usePreview(String schema) {
        if (schema == null) {
            CURRENT.remove();
            PREVIEW.remove();
        } else {
            CURRENT.set(schema);
            PREVIEW.set(Boolean.TRUE);
        }
    }

    /** Whether this thread's reads are served as of a date. */
    public static boolean asOf() {
        return CURRENT.get() != null && PREVIEW.get() == null;
    }

    /**
     * While served as of a date: the schema holding the sheet's ancestor {@code sheetId} as it stood then (null when it
     * did not exist then). Not served as of a date: the live store.
     */
    public static String ancestorSchema(String sheetId) {
        if (CURRENT.get() == null || PREVIEW.get() != null) {
            return LIVE;
        }
        java.util.Map<String, String> m = ANCESTORS.get();
        return m == null ? null : m.get(sheetId);
    }

    /** The schemas holding the sheet's ancestors as they stood on the as-of date, by sheet id (null: none). */
    public static void useAncestors(java.util.Map<String, String> schemas) {
        if (schemas == null) {
            ANCESTORS.remove();
        } else {
            ANCESTORS.set(schemas);
        }
    }

    /** Serve this thread's reads from the schema (null: the live store). */
    public static void use(String schema) {
        if (schema == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(schema);
        }
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        if (bean instanceof DataSource ds && !(bean instanceof SchemaDataSource)) {
            return new SchemaDataSource(ds);
        }
        return bean;
    }

    /** Hands out connections pointed at the thread's schema. */
    static final class SchemaDataSource extends DelegatingDataSource {

        SchemaDataSource(DataSource target) {
            super(target);
        }

        @Override
        public Connection getConnection() throws SQLException {
            return point(super.getConnection());
        }

        @Override
        public Connection getConnection(String username, String password) throws SQLException {
            return point(super.getConnection(username, password));
        }

        private static Connection point(Connection connection) throws SQLException {
            String schema = CURRENT.get();
            connection.setSchema(schema == null ? LIVE : schema);
            return connection;
        }
    }
}
