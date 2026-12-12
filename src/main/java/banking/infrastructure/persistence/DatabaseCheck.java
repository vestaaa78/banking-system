
package banking.infrastructure.persistence;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseCheck {

    public static void main(String[] args) {

        try {
            DatabaseConnection database =
                    new DatabaseConnection();

            try (
                    Connection connection =
                            database.getConnection();

                    Statement statement =
                            connection.createStatement();

                    ResultSet result =
                            statement.executeQuery("SELECT 1")
            ) {
                if (result.next()) {
                    System.out.println(
                            "Подключение к PostgreSQL успешно!"
                    );

                    System.out.println(
                            "Результат SELECT 1: " +
                                    result.getInt(1)
                    );
                }
            }

        } catch (SQLException e) {
            System.err.println(
                    "Не удалось подключиться к PostgreSQL: " +
                            e.getMessage()
            );

        } catch (IllegalStateException e) {
            System.err.println(
                    "Ошибка конфигурации: " + e.getMessage()
            );
        }
    }
}
