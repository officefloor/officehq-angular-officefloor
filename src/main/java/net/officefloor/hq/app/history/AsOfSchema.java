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
