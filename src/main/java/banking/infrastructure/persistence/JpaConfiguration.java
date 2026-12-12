
package banking.infrastructure.persistence;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.util.HashMap;
import java.util.Map;

public class JpaConfiguration {

    private static EntityManagerFactory entityManagerFactory;

    public static EntityManagerFactory getEntityManagerFactory() {

        if (entityManagerFactory == null) {

            Map<String, Object> properties = new HashMap<>();

            properties.put(
                    "jakarta.persistence.jdbc.url",
                    getRequiredEnv("DB_URL")
            );

            properties.put(
                    "jakarta.persistence.jdbc.user",
                    getRequiredEnv("DB_USER")
            );

            properties.put(
                    "jakarta.persistence.jdbc.password",
                    getRequiredEnv("DB_PASSWORD")
            );

            properties.put(
                    "jakarta.persistence.jdbc.driver",
                    "org.postgresql.Driver"
            );

            entityManagerFactory =
                    Persistence.createEntityManagerFactory(
                            "bankingPU",
                            properties
                    );
        }

        return entityManagerFactory;
    }

    private static String getRequiredEnv(String name) {

        String value = System.getenv(name);

        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Не задана переменная окружения: " + name
            );
        }

        return value;
    }

    public static void close() {

        if (entityManagerFactory != null
                && entityManagerFactory.isOpen()) {

            entityManagerFactory.close();
        }
    }
}
