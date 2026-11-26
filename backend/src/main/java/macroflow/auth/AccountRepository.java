package macroflow.auth;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import macroflow.config.DatabaseConfig;

final class AccountRepository {
    Account createAccount(String email, String passwordHash) throws SQLException {
        UUID id = UUID.randomUUID();
        String sql = "INSERT INTO account (id, email, password_hash) VALUES (?, ?, ?)";
        try (Connection connection = DatabaseConfig.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, id);
            statement.setString(2, email);
            statement.setString(3, passwordHash);
            statement.executeUpdate();
            return new Account(id, email);
        } catch (SQLException exception) {
            if ("23505".equals(exception.getSQLState())) {
                throw new DuplicateAccountException(exception);
            }
            throw exception;
        }
    }

    Optional<StoredAccount> findAccountByEmail(String email) throws SQLException {
        String sql = "SELECT id, email, password_hash FROM account WHERE email = ?";
        try (Connection connection = DatabaseConfig.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                Account account = new Account(
                        result.getObject("id", UUID.class),
                        result.getString("email"));
                return Optional.of(new StoredAccount(account, result.getString("password_hash")));
            }
        }
    }

    void createSession(String tokenHash, UUID accountId, Instant expiresAt) throws SQLException {
        String sql = """
                INSERT INTO auth_session (token_hash, account_id, expires_at)
                VALUES (?, ?, ?)
                """;
        try (Connection connection = DatabaseConfig.openConnection()) {
            try (PreparedStatement cleanup = connection.prepareStatement(
                    "DELETE FROM auth_session WHERE expires_at <= CURRENT_TIMESTAMP")) {
                cleanup.executeUpdate();
            }
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, tokenHash);
                statement.setObject(2, accountId);
                statement.setTimestamp(3, Timestamp.from(expiresAt));
                statement.executeUpdate();
            }
        }
    }

    Optional<Account> findAccountForSession(String tokenHash, Instant now) throws SQLException {
        String sql = """
                SELECT account.id, account.email
                FROM auth_session
                JOIN account ON account.id = auth_session.account_id
                WHERE auth_session.token_hash = ? AND auth_session.expires_at > ?
                """;
        try (Connection connection = DatabaseConfig.openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, tokenHash);
            statement.setTimestamp(2, Timestamp.from(now));
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                return Optional.of(new Account(
                        result.getObject("id", UUID.class),
                        result.getString("email")));
            }
        }
    }

    void deleteSession(String tokenHash) throws SQLException {
        try (Connection connection = DatabaseConfig.openConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM auth_session WHERE token_hash = ?")) {
            statement.setString(1, tokenHash);
            statement.executeUpdate();
        }
    }

    boolean deleteAccount(UUID accountId) throws SQLException {
        try (Connection connection = DatabaseConfig.openConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM account WHERE id = ?")) {
            statement.setObject(1, accountId);
            return statement.executeUpdate() == 1;
        }
    }

    record StoredAccount(Account account, String passwordHash) {
    }

    static final class DuplicateAccountException extends SQLException {
        DuplicateAccountException(SQLException cause) {
            super("A conta já existe", cause.getSQLState(), cause);
        }
    }
}
