package banking.infrastructure.persistence;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseCheck {

    public static void main(String[] args) {

        try {
            DatabaseConnection databaseConnection =
                    new DatabaseConnection();

            try (
                    Connection connection =
                            databaseConnection.getConnection();

                    Statement statement =
                            connection.createStatement();

                    ResultSet resultSet =
                            statement.executeQuery("SELECT 1")
            ) {

                if (resultSet.next()) {
                    int result = resultSet.getInt(1);

                    System.out.println(
                            "Подключение к PostgreSQL успешно!"
                    );

                    System.out.println(
                            "Результат SELECT 1: " + result
                    );
                }
            }

        } catch (SQLException e) {
            System.err.println(
                    "Ошибка подключения к PostgreSQL!"
            );

            e.printStackTrace();

        } catch (IllegalStateException e) {
            System.err.println(
                    "Ошибка конфигурации: " + e.getMessage()
            );
        }
    }
}