package macroflow.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public final class AccountService {
    public static final Duration SESSION_TTL = Duration.ofHours(8);

    private final AccountRepository repository;
    private final PasswordHasher passwordHasher;
    private final SecureRandom secureRandom = new SecureRandom();
    private final String dummyPasswordHash;

    public AccountService() {
        repository = new AccountRepository();
        passwordHasher = new PasswordHasher();
        char[] dummyPassword = "not-a-real-password".toCharArray();
        dummyPasswordHash = passwordHasher.hash(dummyPassword);
        Arrays.fill(dummyPassword, '\0');
    }

    public Account register(String emailInput, String passwordInput) throws SQLException {
        String email = normalizeEmail(emailInput);
        char[] password = validatePassword(passwordInput);
        try {
            try {
                return repository.createAccount(email, passwordHasher.hash(password));
            } catch (AccountRepository.DuplicateAccountException exception) {
                throw new AccountAlreadyExistsException();
            }
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    public LoginResult login(String emailInput, String passwordInput) throws SQLException {
        String email = normalizeEmail(emailInput);
        if (passwordInput == null || passwordInput.length() > 128) {
            throw new IllegalArgumentException("Credenciais inválidas");
        }

        char[] password = passwordInput.toCharArray();
        try {
            Optional<AccountRepository.StoredAccount> stored = repository.findAccountByEmail(email);
            if (stored.isEmpty()) {
                passwordHasher.verify(password, dummyPasswordHash);
                throw new AuthenticationException();
            }
            AccountRepository.StoredAccount account = stored.get();
            if (!passwordHasher.verify(password, account.passwordHash())) {
                throw new AuthenticationException();
            }

            byte[] tokenBytes = new byte[32];
            secureRandom.nextBytes(tokenBytes);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
            Instant expiresAt = Instant.now().plus(SESSION_TTL);
            repository.createSession(hashToken(token), account.account().id(), expiresAt);
            return new LoginResult(account.account(), token, expiresAt);
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    public Optional<Account> findCurrentAccount(String token) throws SQLException {
        if (!isSessionToken(token)) {
            return Optional.empty();
        }
        return repository.findAccountForSession(hashToken(token), Instant.now());
    }

    public void logout(String token) throws SQLException {
        if (isSessionToken(token)) {
            repository.deleteSession(hashToken(token));
        }
    }

    public boolean deleteAccount(UUID accountId) throws SQLException {
        if (accountId == null) {
            throw new IllegalArgumentException("Conta inválida");
        }
        return repository.deleteAccount(accountId);
    }

    private static String normalizeEmail(String emailInput) {
        if (emailInput == null) {
            throw new IllegalArgumentException("Informe um e-mail válido");
        }
        String email = emailInput.strip().toLowerCase(Locale.ROOT);
        if (email.length() > 320 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            throw new IllegalArgumentException("Informe um e-mail válido");
        }
        return email;
    }

    private static char[] validatePassword(String passwordInput) {
        if (passwordInput == null || passwordInput.length() < 12 || passwordInput.length() > 128) {
            throw new IllegalArgumentException("A senha deve ter entre 12 e 128 caracteres");
        }
        return passwordInput.toCharArray();
    }

    private static boolean isSessionToken(String token) {
        return token != null && token.matches("[A-Za-z0-9_-]{43}");
    }

    private static String hashToken(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII));
            return java.util.HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 não está disponível", exception);
        }
    }

    public record LoginResult(Account account, String token, Instant expiresAt) {
    }

    public static final class AuthenticationException extends RuntimeException {
        AuthenticationException() {
            super("Credenciais inválidas");
        }
    }

    public static final class AccountAlreadyExistsException extends RuntimeException {
        AccountAlreadyExistsException() {
            super("A conta já existe");
        }
    }
}
