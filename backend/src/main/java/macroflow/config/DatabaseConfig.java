package macroflow.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public final class DatabaseConfig {
    private DatabaseConfig() {
    }

    public static Connection openConnection() throws SQLException {
        String url = requiredEnvironmentVariable("DATABASE_URL");
        if (!url.startsWith("jdbc:postgresql://")) {
            throw new IllegalStateException("DATABASE_URL deve usar o prefixo jdbc:postgresql://");
        }

        Properties credentials = new Properties();
        credentials.setProperty("user", requiredEnvironmentVariable("DATABASE_USER"));
        credentials.setProperty("password", requiredEnvironmentVariable("DATABASE_PASSWORD"));
        return DriverManager.getConnection(url, credentials);
    }

    private static String requiredEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("A variável de ambiente " + name + " não foi configurada");
        }
        return value;
    }
}