package banking.infrastructure.persistence;

import org.postgresql.ds.PGSimpleDataSource;

import java.sql.Connection;
import java.sql.SQLException;

public class DatabaseConnection {

    private final PGSimpleDataSource dataSource;

    public DatabaseConnection() {
        dataSource = new PGSimpleDataSource();

        String host = getEnv("DB_HOST", "localhost");
        int port = Integer.parseInt(getEnv("DB_PORT", "55432"));
        String database = getEnv("DB_NAME", "bank");
        String user = getRequiredEnv("DB_USER");
        String password = getRequiredEnv("DB_PASSWORD");

        dataSource.setServerNames(new String[]{host});
        dataSource.setPortNumbers(new int[]{port});
        dataSource.setDatabaseName(database);
        dataSource.setUser(user);
        dataSource.setPassword(password);
    }

    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    private String getEnv(String name, String defaultValue) {
        String value = System.getenv(name);

        if (value == null || value.isBlank()) {
            return defaultValue;
        }

        return value;
    }

    private String getRequiredEnv(String name) {
        String value = System.getenv(name);

        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Не задана переменная окружения: " + name
            );
        }

        return value;
    }
}