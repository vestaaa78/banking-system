
package banking.infrastructure.persistence;

import org.postgresql.ds.PGSimpleDataSource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

public class DatabaseConnection {

    private final DataSource dataSource;

    public DatabaseConnection() {
        String url = getRequiredEnv("DB_URL");
        String user = getRequiredEnv("DB_USER");
        String password = getRequiredEnv("DB_PASSWORD");

        PGSimpleDataSource postgres = new PGSimpleDataSource();

        postgres.setURL(url);
        postgres.setUser(user);
        postgres.setPassword(password);

        this.dataSource = postgres;
    }

    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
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
