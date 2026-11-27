package net.officefloor.hq.app.sheet;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.DelegatingDataSource;

/**
 * A data source whose connections run against another schema: each connection it hands out is switched to
 * the schema, and switched back to PUBLIC when closed (returned to the pool).
 */
final class SchemaDataSource extends DelegatingDataSource {

    private final String schema;

    private SchemaDataSource(DataSource target, String schema) {
        super(target);
        this.schema = schema;
    }

    static DataSource of(DataSource target, String schema) {
        return new SchemaDataSource(target, schema);
    }

    @Override
    public Connection getConnection() throws SQLException {
        return inSchema(super.getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return inSchema(super.getConnection(username, password));
    }

    private Connection inSchema(Connection connection) throws SQLException {
        String was = connection.getSchema();
        connection.setSchema(schema);
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                new Class<?>[] { Connection.class }, (proxy, method, args) -> {
                    if ("close".equals(method.getName()) && !connection.isClosed()) {
                        connection.setSchema(was == null ? "PUBLIC" : was);
                    }
                    try {
                        return method.invoke(connection, args);
                    } catch (InvocationTargetException e) {
                        throw e.getTargetException();
                    }
                });
    }
}
