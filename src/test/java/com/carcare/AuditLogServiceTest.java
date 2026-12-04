package com.carcare;

import com.carcare.dal.AuditLogDAO;
import com.carcare.dal.DBContext;
import com.carcare.model.AuditLog;
import com.carcare.model.User;
import com.carcare.service.AuditLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.StringWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AuditLogServiceTest {

    @Test
    void sanitizedJsonRedactsSensitiveKeysAndPreservesDiffFields() {
        Map<String, Object> payload = AuditLogService.mapOf(
                "username", "customer1",
                "password", "Secret123",
                "newPassword", "Secret456",
                "tokenHash", "abc123token",
                "otp", "998877",
                "csrfToken", "csrf-val",
                "jsessionid", "sess-val",
                "base_price", 250000
        );

        String json = AuditLogService.toSanitizedJson(payload);
        assertNotNull(json);
        assertTrue(json.contains("\"username\": \"customer1\""));
        assertTrue(json.contains("\"base_price\": 250000"));
        assertFalse(json.contains("Secret123"));
        assertFalse(json.contains("Secret456"));
        assertFalse(json.contains("abc123token"));
        assertFalse(json.contains("998877"));
        assertFalse(json.contains("csrf-val"));
        assertFalse(json.contains("sess-val"));
        assertTrue(json.contains("***REDACTED***"));
    }

    @Test
    void sanitizeErrorMessageMasksSecrets() {
        String sanitized = AuditLogService.sanitizeErrorMessage("Auth fail for password=MyPass123, token=xyz");
        assertNotNull(sanitized);
        assertFalse(sanitized.contains("MyPass123"));
        assertFalse(sanitized.contains("xyz"));
        assertTrue(sanitized.contains("***REDACTED***"));
    }

    @Test
    void exportCsvAddsBomAndGuardsFormulaInjection() throws Exception {
        AuditLog row = new AuditLog();
        row.setAuditId(42L);
        row.setActorUsername("=cmd|'/c calc'!A0");
        row.setActorRole("ADMIN");
        row.setModuleName("SERVICE");
        row.setActionName("PRICE_CHANGE");
        row.setEntityType("SERVICE");
        row.setEntityId("1");
        row.setTargetSummary("Rửa xe, \"cao cấp\"");
        row.setOldValue("{\"base_price\": 100000}");
        row.setNewValue("{\"base_price\": 120000}");
        row.setStatus("SUCCESS");
        row.setIpAddress("127.0.0.1");
        row.setCreatedAt(Timestamp.valueOf("2026-12-03 10:00:00"));

        AuditLogDAO stubDao = new AuditLogDAO() {
            @Override
            public List<AuditLog> findAllForExport(AuditLog.Filter filter, int maxRows) {
                return List.of(row);
            }
        };

        AuditLogService service = new AuditLogService(stubDao);
        StringWriter sw = new StringWriter();
        service.exportCsv(new AuditLog.Filter(), sw);
        String csv = sw.toString();

        assertTrue(csv.startsWith("\uFEFFID,"));
        assertTrue(csv.contains("\"'=cmd|'/c calc'!A0\""));
        assertTrue(csv.contains("\"Rửa xe, \"\"cao cấp\"\"\""));
        assertTrue(csv.contains("PRICE_CHANGE"));
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "CARCARE_DB_TESTS", matches = "true")
    void daoInsertsFiltersPaginatesAndCleansUpCleanly() throws Exception {
        String marker = "AUDIT_IT_" + UUID.randomUUID().toString().substring(0, 8);
        AuditLogDAO dao = new AuditLogDAO();
        AuditLogService service = new AuditLogService(dao);
        long id1 = -1L;
        long id2 = -1L;

        try {
            User actor = AuditLogService.actorOf(0, marker + "_admin", "ADMIN");
            AuditLog first = service.buildLog(
                    null, actor, marker + "_admin", "SERVICE", "PRICE_CHANGE",
                    "SERVICE", "999", marker + " Rửa xe",
                    AuditLogService.mapOf("base_price", 100000),
                    AuditLogService.mapOf("base_price", 150000),
                    true, null
            );
            try (Connection conn = DBContext.getConnection()) {
                conn.setAutoCommit(false);
                id1 = dao.insert(conn, first);
                conn.commit();
            }
            assertTrue(id1 > 0);

            AuditLog second = service.buildLog(
                    null, null, marker + "_anon", "AUTH", "LOGIN_FAILED",
                    "USER", null, marker + " Fail",
                    null, null, false, "Sai mật khẩu"
            );
            id2 = dao.insert(second);
            assertTrue(id2 > 0);

            AuditLog.Filter f = new AuditLog.Filter();
            f.setKeyword(marker);
            AuditLog.Summary summary = service.getSummary(f);
            assertEquals(2L, summary.getTotalCount());
            assertEquals(1L, summary.getSuccessCount());
            assertEquals(1L, summary.getFailedCount());

            AuditLog.Filter adminOnly = new AuditLog.Filter();
            adminOnly.setKeyword(marker);
            adminOnly.setExcludeSecurityModules(true);
            assertEquals(1, service.countFiltered(adminOnly));

            List<AuditLog> page1 = service.search(f, 1, 1);
            assertEquals(1, page1.size());
            List<AuditLog> page2 = service.search(f, 2, 1);
            assertEquals(1, page2.size());
            assertNotEquals(page1.get(0).getAuditId(), page2.get(0).getAuditId());

            AuditLog loaded = service.getById(id1);
            assertNotNull(loaded);
            assertEquals("PRICE_CHANGE", loaded.getActionName());
            assertTrue(loaded.getOldValue().contains("100000"));
            assertTrue(loaded.getNewValue().contains("150000"));
        } finally {
            try (Connection conn = DBContext.getConnection();
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM audit_logs WHERE audit_id IN (?, ?)")) {
                ps.setLong(1, id1);
                ps.setLong(2, id2);
                ps.executeUpdate();
            }
        }
    }
}
