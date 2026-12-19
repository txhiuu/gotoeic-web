package com.nhom5.toeicbackend;

import com.nhom5.toeicbackend.config.AdminBootstrapInitializer;
import com.nhom5.toeicbackend.dao.UserDAO;
import com.nhom5.toeicbackend.model.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@ExtendWith(OutputCaptureExtension.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:bootstrap_admin_db;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "app.bootstrap.admin.email=Bootstrap.Admin@GoToeic.local",
        "app.bootstrap.admin.password=ProdAdmin!2026#Secure",
        "app.bootstrap.admin.full-name=Production Admin"
})
class WpFAdminBootstrapTest {

    private static final Pattern BCRYPT_PATTERN =
            Pattern.compile("^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$");

    @Autowired
    private UserDAO userDAO;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdminBootstrapInitializer bootstrapInitializer;

    @Test
    @DisplayName("ADM-BOOT-01: Startup bootstrap creates ADMIN once with BCrypt hash, logs no secret, and unlocks /api/admin/**")
    void testBootstrapAdminCreatedSecurelyAndUsable(CapturedOutput output) throws Exception {
        Optional<User> createdOpt = userDAO.getNGUOIDUNG("bootstrap.admin@gotoeic.local");
        assertTrue(createdOpt.isPresent(), "Bootstrap admin must be created automatically at startup");

        User created = createdOpt.get();
        assertEquals("ADMIN", created.getRole());
        assertTrue(created.getIsActive());
        assertEquals("Production Admin", created.getFullName());

        String storedHash = jdbcTemplate.queryForObject(
                "SELECT password FROM users WHERE LOWER(email) = ?",
                String.class,
                "bootstrap.admin@gotoeic.local"
        );
        assertNotNull(storedHash);
        assertTrue(BCRYPT_PATTERN.matcher(storedHash).matches(), "Admin password must be BCrypt-encoded");
        assertNotEquals("ProdAdmin!2026#Secure", storedHash);
        assertTrue(passwordEncoder.matches("ProdAdmin!2026#Secure", storedHash));

        // Ensure neither plaintext password nor BCrypt hash appears in application logs
        String logs = output.getAll();
        assertFalse(logs.contains("ProdAdmin!2026#Secure"), "Logs must never leak raw bootstrap password");
        assertFalse(logs.contains(storedHash), "Logs must never leak BCrypt hash");

        // Verify login & Admin authorization end-to-end
        MockHttpSession adminSession = CsrfTestSupport.loginWithCsrf(
                mockMvc, "bootstrap.admin@gotoeic.local", "ProdAdmin!2026#Secure");
        mockMvc.perform(get("/api/admin/exams").session(adminSession))
                .andExpect(status().isOk());

        // Re-running bootstrap with a DIFFERENT password MUST NOT overwrite existing Admin password
        AdminBootstrapInitializer rerunAttempt = new AdminBootstrapInitializer(userDAO);
        ReflectionTestUtils.setField(rerunAttempt, "adminEmail", "bootstrap.admin@gotoeic.local");
        ReflectionTestUtils.setField(rerunAttempt, "adminPassword", "AnotherPassword!999");
        assertFalse(rerunAttempt.bootstrapAdminIfConfigured(), "Existing admin account must not be overwritten");

        String hashAfterRerun = jdbcTemplate.queryForObject(
                "SELECT password FROM users WHERE LOWER(email) = ?",
                String.class,
                "bootstrap.admin@gotoeic.local"
        );
        assertEquals(storedHash, hashAfterRerun);
        assertTrue(userDAO.checkLogin("bootstrap.admin@gotoeic.local", "ProdAdmin!2026#Secure"));
        assertFalse(userDAO.checkLogin("bootstrap.admin@gotoeic.local", "AnotherPassword!999"));
    }

    @Test
    @DisplayName("ADM-BOOT-02: Missing env vars skip bootstrap; weak passwords & invalid emails are rejected; existing users preserved")
    void testBootstrapGuardsAndExistingStudentProtection() {
        AdminBootstrapInitializer missingEmail = new AdminBootstrapInitializer(userDAO);
        ReflectionTestUtils.setField(missingEmail, "adminEmail", "");
        ReflectionTestUtils.setField(missingEmail, "adminPassword", "ValidPass!2026");
        assertFalse(missingEmail.bootstrapAdminIfConfigured());

        AdminBootstrapInitializer missingPassword = new AdminBootstrapInitializer(userDAO);
        ReflectionTestUtils.setField(missingPassword, "adminEmail", "new.admin@gotoeic.local");
        ReflectionTestUtils.setField(missingPassword, "adminPassword", "   ");
        assertFalse(missingPassword.bootstrapAdminIfConfigured());
        assertTrue(userDAO.getNGUOIDUNG("new.admin@gotoeic.local").isEmpty());

        AdminBootstrapInitializer invalidEmail = new AdminBootstrapInitializer(userDAO);
        ReflectionTestUtils.setField(invalidEmail, "adminEmail", "not-an-email");
        ReflectionTestUtils.setField(invalidEmail, "adminPassword", "ValidPass!2026");
        assertThrows(IllegalStateException.class, invalidEmail::bootstrapAdminIfConfigured);

        AdminBootstrapInitializer shortWeak = new AdminBootstrapInitializer(userDAO);
        ReflectionTestUtils.setField(shortWeak, "adminEmail", "weak.admin@gotoeic.local");
        ReflectionTestUtils.setField(shortWeak, "adminPassword", "abc12");
        assertThrows(IllegalStateException.class, shortWeak::bootstrapAdminIfConfigured);

        AdminBootstrapInitializer digitsOnlyWeak = new AdminBootstrapInitializer(userDAO);
        ReflectionTestUtils.setField(digitsOnlyWeak, "adminEmail", "weak2.admin@gotoeic.local");
        ReflectionTestUtils.setField(digitsOnlyWeak, "adminPassword", "987654321");
        assertThrows(IllegalStateException.class, digitsOnlyWeak::bootstrapAdminIfConfigured);

        // Existing STUDENT email cannot be hijacked or escalated via bootstrap
        AdminBootstrapInitializer existingStudent = new AdminBootstrapInitializer(userDAO);
        ReflectionTestUtils.setField(existingStudent, "adminEmail", "student@gmail.com");
        ReflectionTestUtils.setField(existingStudent, "adminPassword", "OverrideAttempt!2026");
        assertFalse(existingStudent.bootstrapAdminIfConfigured());
        User studentAfter = userDAO.getNGUOIDUNG("student@gmail.com").orElseThrow();
        assertEquals("STUDENT", studentAfter.getRole());

        assertNotNull(bootstrapInitializer);
    }

    @Test
    @DisplayName("ADM-BOOT-03: Production SQL schema/seed contains zero hardcoded starter user accounts or weak passwords")
    void testProductionSqlHasNoStarterAdminPasswords() throws Exception {
        Path schemaPath = Files.exists(Path.of("database/schema/gotoeic.sql"))
                ? Path.of("database/schema/gotoeic.sql")
                : Path.of("..", "database", "schema", "gotoeic.sql");
        String sql = Files.readString(schemaPath);
        assertFalse(sql.contains("INSERT INTO users"), "gotoeic.sql must not seed hardcoded starter users");
        assertFalse(sql.contains("admin@gmail.com"), "gotoeic.sql must not seed hardcoded admin@gmail.com");
        String legacyWeakLiteral = "'" + "123" + "456'";
        assertFalse(sql.contains(legacyWeakLiteral), "gotoeic.sql must never contain default password literals");
    }
}
