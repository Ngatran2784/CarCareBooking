package com.carcare;

import com.carcare.controller.VehicleServlet;
import com.carcare.dal.BookingDAO;
import com.carcare.dal.DBContext;
import com.carcare.dal.DispatchDAO;
import com.carcare.dal.NotificationDAO;
import com.carcare.dal.OperationsDAO;
import com.carcare.dal.UserDAO;
import com.carcare.model.User;
import com.carcare.service.OperatingRules;
import com.carcare.service.WorkOrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.sql.Connection;
import java.sql.Date;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.carcare.dal.JobDAO.*;
import static org.junit.jupiter.api.Assertions.*;

/** Regression tests for business logic, error handling, and missing feature fixes. */
class AuditFixRegressionTest {

    @Test
    void formatPhotoCaptionEncodesBeforeAfterAndTruncatesSafely() {
        assertEquals("[BEFORE]", WorkOrderService.formatPhotoCaption(null, null));
        assertEquals("[BEFORE] Xước cản trước", WorkOrderService.formatPhotoCaption("BEFORE", "  [AFTER] Xước cản trước "));
        assertEquals("[AFTER] Đã phủ bóng", WorkOrderService.formatPhotoCaption("after", "Đã phủ bóng"));
        String longCap = "A".repeat(250);
        assertThrows(IllegalArgumentException.class, () -> WorkOrderService.formatPhotoCaption("AFTER", longCap));
    }

    @Test
    void operatingRulesAdvanceDaysBoundaries() {
        assertDoesNotThrow(() -> OperatingRules.advanceDays(0));
        assertDoesNotThrow(() -> OperatingRules.advanceDays(30));
        assertDoesNotThrow(() -> OperatingRules.advanceDays(365));
        assertThrows(IllegalArgumentException.class, () -> OperatingRules.advanceDays(-1));
        assertThrows(IllegalArgumentException.class, () -> OperatingRules.advanceDays(366));
    }

    @Test
    void vehicleTypesIncludeTruckAndVan() {
        assertTrue(VehicleServlet.VEHICLE_TYPES.contains("TRUCK"));
        assertTrue(VehicleServlet.VEHICLE_TYPES.contains("VAN"));
        assertTrue(VehicleServlet.VEHICLE_TYPES.contains("SEDAN"));
    }

    @Test
    void authenticateStrictlyThrowsOnDatabaseOutage() {
        UserDAO brokenDao = new UserDAO() {
            @Override
            public User findByUsernameOrEmailStrict(String identifier) throws SQLException {
                throw new SQLException("Simulated DB connection refused");
            }
        };
        assertThrows(SQLException.class, () -> brokenDao.authenticateStrictly("admin@carcare.vn", "Admin@123"));
        assertNull(brokenDao.authenticate("admin@carcare.vn", "Admin@123"));
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "CARCARE_DB_TESTS", matches = "true")
    void cancellingAssignedBookingReleasesAssignmentsAndFreesBayForReuse() throws Exception {
        BookingDAO bookingDAO = new BookingDAO();
        DispatchDAO dispatchDAO = new DispatchDAO();
        int bookingA = 0, bookingB = 0, shiftId = 0, skillId = 0;
        boolean addedShift = false, addedSkill = false;

        try (Connection c = DBContext.getConnection()) {
            Map<String, Object> admin = one(c, "SELECT user_id FROM users WHERE status='ACTIVE' ORDER BY user_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
            int actorId = number(admin, "user_id");
            Map<String, Object> veh = one(c, "SELECT vehicle_id, customer_id FROM vehicles ORDER BY vehicle_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
            Map<String, Object> srv = one(c, "SELECT service_id, base_price, estimated_duration_minutes, COALESCE(bay_type,'WASHING') bt FROM services WHERE status='ACTIVE' AND COALESCE(bay_type,'WASHING')='WASHING' ORDER BY service_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
            Map<String, Object> bay = one(c, "SELECT bay_id FROM service_bays WHERE bay_type='WASHING' AND status='AVAILABLE' ORDER BY bay_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
            Map<String, Object> tech = one(c, "SELECT s.staff_id FROM staff s JOIN users u ON u.user_id=s.user_id JOIN user_roles ur ON ur.user_id=u.user_id JOIN roles r ON r.role_id=ur.role_id WHERE r.role_name='TECHNICIAN' AND u.status='ACTIVE' AND s.status<>'OFF_DUTY' ORDER BY s.staff_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");

            int custId = number(veh, "customer_id");
            int vehId = number(veh, "vehicle_id");
            int serviceId = number(srv, "service_id");
            int bayId = number(bay, "bay_id");
            int techId = number(tech, "staff_id");
            LocalDate testDate = LocalDate.now().plusDays(12);
            LocalDateTime start = LocalDateTime.of(testDate, LocalTime.of(9, 0));
            LocalDateTime end = start.plusMinutes(number(srv, "estimated_duration_minutes"));

            try {
                if (rows(c, "SELECT shift_id FROM work_shifts WHERE staff_id=? AND shift_date=? AND status IN ('SCHEDULED','ATTENDED') AND start_time<='09:00:00' AND end_time>='12:00:00'", techId, Date.valueOf(testDate)).isEmpty()) {
                    shiftId = insertKey(c, "INSERT INTO work_shifts(staff_id,shift_date,start_time,end_time,status) VALUES (?,?,'08:00:00','17:00:00','SCHEDULED')", techId, Date.valueOf(testDate));
                    addedShift = true;
                }
                if (rows(c, "SELECT skill_id FROM technician_skills WHERE staff_id=? AND service_id=?", techId, serviceId).isEmpty()) {
                    skillId = insertKey(c, "INSERT INTO technician_skills(staff_id,service_id,proficiency_level) VALUES (?,?,'EXPERT')", techId, serviceId);
                    addedSkill = true;
                }

                bookingA = insertKey(c, "INSERT INTO bookings(booking_code,customer_id,vehicle_id,booking_time,status) VALUES (?,?,?,?,'CONFIRMED')",
                        "REG" + UUID.randomUUID().toString().substring(0, 10), custId, vehId, start);
                execute(c, "INSERT INTO booking_services(booking_id,service_id,price) VALUES (?,?,?)", bookingA, serviceId, srv.get("base_price"));

                String err = dispatchDAO.assignOrReassignStage(bookingA, null, bayId, techId, start, end, "WASHING", List.of(serviceId), actorId);
                assertNull(err, "Initial dispatch should succeed: " + err);

                assertTrue(bookingDAO.transitionStatus(bookingA, "cancel", number(one(c, "SELECT user_id FROM customers WHERE customer_id=?", custId), "user_id"), "Khách hủy kiểm thử"));
                assertEquals("CANCELLED", one(c, "SELECT status FROM bookings WHERE booking_id=?", bookingA).get("status"));
                List<Map<String, Object>> asgs = rows(c, "SELECT status FROM assignments WHERE booking_id=?", bookingA);
                assertEquals(1, asgs.size(), "Assignment history must be preserved");
                assertEquals("REASSIGNED", asgs.get(0).get("status"), "Released assignment must be REASSIGNED");

                bookingB = insertKey(c, "INSERT INTO bookings(booking_code,customer_id,vehicle_id,booking_time,status) VALUES (?,?,?,?,'CONFIRMED')",
                        "REG" + UUID.randomUUID().toString().substring(0, 10), custId, vehId, start);
                execute(c, "INSERT INTO booking_services(booking_id,service_id,price) VALUES (?,?,?)", bookingB, serviceId, srv.get("base_price"));

                String reuseErr = dispatchDAO.assignOrReassignStage(bookingB, null, bayId, techId, start, end, "WASHING", List.of(serviceId), actorId);
                assertNull(reuseErr, "Bay and tech must be reusable after cancelling previous booking: " + reuseErr);
            } finally {
                if (bookingB > 0) {
                    execute(c, "DELETE FROM booking_history WHERE booking_id=?", bookingB);
                    execute(c, "DELETE FROM assignments WHERE booking_id=?", bookingB);
                    execute(c, "DELETE FROM booking_services WHERE booking_id=?", bookingB);
                    execute(c, "DELETE FROM bookings WHERE booking_id=?", bookingB);
                }
                if (bookingA > 0) {
                    execute(c, "DELETE FROM booking_history WHERE booking_id=?", bookingA);
                    execute(c, "DELETE FROM assignments WHERE booking_id=?", bookingA);
                    execute(c, "DELETE FROM booking_services WHERE booking_id=?", bookingA);
                    execute(c, "DELETE FROM bookings WHERE booking_id=?", bookingA);
                }
                if (addedSkill && skillId > 0) execute(c, "DELETE FROM technician_skills WHERE skill_id=?", skillId);
                if (addedShift && shiftId > 0) execute(c, "DELETE FROM work_shifts WHERE shift_id=?", shiftId);
            }
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "CARCARE_DB_TESTS", matches = "true")
    void dispatchRejectsOffDutyAndRollsBackFailedMultiStageAutoAssign() throws Exception {
        DispatchDAO dispatchDAO = new DispatchDAO();
        int bookingId = 0, shiftId = 0, skillId = 0;
        String origStatus = "AVAILABLE";
        String origDetLevel = null;
        int techId = 0;
        int detSrvId = 0;

        try (Connection c = DBContext.getConnection()) {
            Map<String, Object> admin = one(c, "SELECT user_id FROM users WHERE status='ACTIVE' ORDER BY user_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
            int actorId = number(admin, "user_id");
            Map<String, Object> veh = one(c, "SELECT vehicle_id, customer_id FROM vehicles ORDER BY vehicle_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
            Map<String, Object> washSrv = one(c, "SELECT service_id, base_price FROM services WHERE status='ACTIVE' AND COALESCE(bay_type,'WASHING')='WASHING' ORDER BY service_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
            Map<String, Object> detSrv = one(c, "SELECT service_id, base_price FROM services WHERE status='ACTIVE' AND bay_type='DETAILING' ORDER BY service_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
            Map<String, Object> washBay = one(c, "SELECT bay_id FROM service_bays WHERE bay_type='WASHING' AND status='AVAILABLE' ORDER BY bay_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
            Map<String, Object> tech = one(c, "SELECT s.staff_id, s.status FROM staff s JOIN users u ON u.user_id=s.user_id JOIN user_roles ur ON ur.user_id=u.user_id JOIN roles r ON r.role_id=ur.role_id WHERE r.role_name='TECHNICIAN' AND u.status='ACTIVE' ORDER BY s.staff_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
            techId = number(tech, "staff_id");
            origStatus = String.valueOf(tech.get("status"));

            LocalDate testDate = LocalDate.now().plusDays(13);
            LocalDateTime start = LocalDateTime.of(testDate, LocalTime.of(10, 0));

            try {
                shiftId = insertKey(c, "INSERT INTO work_shifts(staff_id,shift_date,start_time,end_time,status) VALUES (?,?,'08:00:00','17:00:00','SCHEDULED')", techId, Date.valueOf(testDate));
                if (rows(c, "SELECT skill_id FROM technician_skills WHERE staff_id=? AND service_id=?", techId, washSrv.get("service_id")).isEmpty()) {
                    skillId = insertKey(c, "INSERT INTO technician_skills(staff_id,service_id,proficiency_level) VALUES (?,?,'EXPERT')", techId, washSrv.get("service_id"));
                }

                // 1. Set technician OFF_DUTY and confirm exclusion + rejection
                execute(c, "UPDATE staff SET status='OFF_DUTY' WHERE staff_id=?", techId);
                final int tid = techId;
                assertTrue(dispatchDAO.getActiveTechnicians().stream().noneMatch(t -> ((Number) t.get("staffId")).intValue() == tid));

                bookingId = insertKey(c, "INSERT INTO bookings(booking_code,customer_id,vehicle_id,booking_time,status) VALUES (?,?,?,?,'CONFIRMED')",
                        "OFF" + UUID.randomUUID().toString().substring(0, 10), veh.get("customer_id"), veh.get("vehicle_id"), start);
                execute(c, "INSERT INTO booking_services(booking_id,service_id,price) VALUES (?,?,?)", bookingId, washSrv.get("service_id"), washSrv.get("base_price"));
                execute(c, "INSERT INTO booking_services(booking_id,service_id,price) VALUES (?,?,?)", bookingId, detSrv.get("service_id"), detSrv.get("base_price"));

                String offErr = dispatchDAO.assignOrReassignStage(
                        bookingId, null, number(washBay, "bay_id"), techId, start, start.plusMinutes(30),
                        "WASHING", List.of(number(washSrv, "service_id")), actorId);
                assertNotNull(offErr);
                assertTrue(offErr.contains("OFF_DUTY"), "Error must explicitly reject OFF_DUTY technician: " + offErr);

                // 2. Restore tech AVAILABLE, delete any shifts on testDate for other techs' DETAILING or remove DETAILING skills temporarily?
                // Even simpler: temporarily set DETAILING bays to MAINTENANCE is avoided; instead use a date with only techId having shift AND techId lacks detSrv skill!
                execute(c, "UPDATE staff SET status='AVAILABLE' WHERE staff_id=?", techId);
                detSrvId = number(detSrv, "service_id");
                List<Map<String, Object>> detSkills = rows(c, "SELECT proficiency_level FROM technician_skills WHERE staff_id=? AND service_id=?", techId, detSrvId);
                if (!detSkills.isEmpty()) {
                    origDetLevel = String.valueOf(detSkills.get(0).get("proficiency_level"));
                    execute(c, "DELETE FROM technician_skills WHERE staff_id=? AND service_id=?", techId, detSrvId);
                }
                execute(c, "UPDATE work_shifts SET status='ABSENT' WHERE shift_date=? AND staff_id<>?", Date.valueOf(testDate), techId);

                String autoErr = dispatchDAO.autoAssignBooking(bookingId, actorId);
                assertNotNull(autoErr, "Multi-stage autoAssign must fail when stage 2 has no qualified tech");
                assertEquals(0, rows(c, "SELECT assignment_id FROM assignments WHERE booking_id=?", bookingId).size(),
                        "Failed multi-stage autoAssignBooking must roll back stage 1 completely");
            } finally {
                if (techId > 0) execute(c, "UPDATE staff SET status=? WHERE staff_id=?", origStatus, techId);
                if (origDetLevel != null && techId > 0 && detSrvId > 0) {
                    execute(c, "MERGE technician_skills WITH (HOLDLOCK) AS target "
                            + "USING (VALUES (CAST(? AS int), CAST(? AS int), ?)) AS source(staff_id,service_id,proficiency_level) "
                            + "ON target.staff_id=source.staff_id AND target.service_id=source.service_id "
                            + "WHEN NOT MATCHED THEN INSERT (staff_id,service_id,proficiency_level) "
                            + "VALUES (source.staff_id,source.service_id,source.proficiency_level);", techId, detSrvId, origDetLevel);
                }
                if (bookingId > 0) {
                    execute(c, "DELETE FROM booking_history WHERE booking_id=?", bookingId);
                    execute(c, "DELETE FROM assignments WHERE booking_id=?", bookingId);
                    execute(c, "DELETE FROM booking_services WHERE booking_id=?", bookingId);
                    execute(c, "DELETE FROM bookings WHERE booking_id=?", bookingId);
                }
                if (skillId > 0) execute(c, "DELETE FROM technician_skills WHERE skill_id=?", skillId);
                if (shiftId > 0) execute(c, "DELETE FROM work_shifts WHERE shift_id=?", shiftId);
            }
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "CARCARE_DB_TESTS", matches = "true")
    void multiStageWorkOrderAntiSelfQcAndNotificationDedupAndSettings() throws Exception {
        WorkOrderService wo = new WorkOrderService();
        NotificationDAO notifDAO = new NotificationDAO();
        OperationsDAO opsDAO = new OperationsDAO();
        int bookingId = 0, jobId = 0, asg1 = 0, asg2 = 0, asgUnused = 0, notifId = 0;
        String origMaxDays = "30";

        try (Connection c = DBContext.getConnection()) {
            origMaxDays = opsDAO.settings().getOrDefault("MAX_ADVANCE_BOOKING_DAYS", "30");
            Map<String, Object> adminRow = one(c, "SELECT TOP (1) u.user_id, u.username, u.full_name FROM users u JOIN roles r ON r.role_id=u.role_id WHERE r.role_name='ADMIN' AND u.status='ACTIVE'");
            int adminUserId = number(adminRow, "user_id");
            User adminUser = new UserDAO().findById(adminUserId);

            List<Map<String, Object>> techs = rows(c, "SELECT s.staff_id, s.user_id FROM staff s JOIN users u ON u.user_id=s.user_id JOIN user_roles ur ON ur.user_id=u.user_id JOIN roles r ON r.role_id=ur.role_id WHERE r.role_name='TECHNICIAN' AND u.status='ACTIVE' AND s.status<>'OFF_DUTY' AND NOT EXISTS (SELECT 1 FROM assignments a WHERE a.technician_id=s.staff_id AND a.status='IN_PROGRESS') ORDER BY s.staff_id OFFSET 0 ROWS FETCH NEXT 2 ROWS ONLY");
            assertTrue(techs.size() >= 1);
            int tech1Staff = number(techs.get(0), "staff_id");
            User tech1User = new UserDAO().findById(number(techs.get(0), "user_id"));

            Map<String, Object> veh = one(c, "SELECT vehicle_id, customer_id FROM vehicles ORDER BY vehicle_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
            Map<String, Object> washSrv = one(c, "SELECT service_id, base_price FROM services WHERE status='ACTIVE' AND COALESCE(bay_type,'WASHING')='WASHING' ORDER BY service_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
            Map<String, Object> detSrv = one(c, "SELECT service_id, base_price FROM services WHERE status='ACTIVE' AND bay_type='DETAILING' ORDER BY service_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
            Map<String, Object> washBay = one(c, "SELECT bay_id FROM service_bays WHERE bay_type='WASHING' AND status='AVAILABLE' AND NOT EXISTS (SELECT 1 FROM assignments a WHERE a.bay_id=service_bays.bay_id AND a.status='IN_PROGRESS') ORDER BY bay_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
            Map<String, Object> detBay = one(c, "SELECT bay_id FROM service_bays WHERE bay_type='DETAILING' AND status='AVAILABLE' AND NOT EXISTS (SELECT 1 FROM assignments a WHERE a.bay_id=service_bays.bay_id AND a.status='IN_PROGRESS') ORDER BY bay_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
            Map<String, Object> mechBay = one(c, "SELECT bay_id FROM service_bays WHERE bay_type='MECHANICAL' ORDER BY bay_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
            Map<String, Object> inspector = one(c, "SELECT s.staff_id FROM staff s JOIN users u ON u.user_id=s.user_id WHERE s.staff_id<>? AND s.status<>'OFF_DUTY' AND u.status='ACTIVE' ORDER BY s.staff_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY", tech1Staff);

            try {
                LocalDateTime t0 = LocalDateTime.now().plusDays(14).withHour(9).withMinute(0).withSecond(0).withNano(0);
                bookingId = insertKey(c, "INSERT INTO bookings(booking_code,customer_id,vehicle_id,booking_time,status) VALUES (?,?,?,?,'CONFIRMED')",
                        "MS" + UUID.randomUUID().toString().substring(0, 10), veh.get("customer_id"), veh.get("vehicle_id"), t0);
                execute(c, "INSERT INTO booking_services(booking_id,service_id,price) VALUES (?,?,?)", bookingId, washSrv.get("service_id"), washSrv.get("base_price"));
                execute(c, "INSERT INTO booking_services(booking_id,service_id,price) VALUES (?,?,?)", bookingId, detSrv.get("service_id"), detSrv.get("base_price"));

                asg1 = insertKey(c, "INSERT INTO assignments(booking_id,bay_id,technician_id,start_time,estimated_end_time,status) VALUES (?,?,?,?,?,'ASSIGNED')",
                        bookingId, washBay.get("bay_id"), tech1Staff, t0, t0.plusMinutes(30));
                asg2 = insertKey(c, "INSERT INTO assignments(booking_id,bay_id,technician_id,start_time,estimated_end_time,status) VALUES (?,?,?,?,?,'ASSIGNED')",
                        bookingId, detBay.get("bay_id"), tech1Staff, t0.plusMinutes(30), t0.plusMinutes(75));
                asgUnused = insertKey(c, "INSERT INTO assignments(booking_id,bay_id,technician_id,start_time,estimated_end_time,status) VALUES (?,?,?,?,?,'ASSIGNED')",
                        bookingId, mechBay.get("bay_id"), tech1Staff, t0.plusMinutes(75), t0.plusMinutes(105));

                jobId = wo.checkIn(bookingId, wo.actorStaffId(adminUser), 12345, "HALF", "Bình thường", "Không", List.of(), "BEFORE", "Ảnh đầu vào", adminUser);
                wo.start(jobId, tech1User);
                assertEquals("IN_PROGRESS", one(c, "SELECT status FROM assignments WHERE assignment_id=?", asg1).get("status"));
                assertEquals("ASSIGNED", one(c, "SELECT status FROM assignments WHERE assignment_id=?", asg2).get("status"));

                List<Map<String, Object>> items = wo.items(jobId, tech1User);
                assertEquals(2, items.size());
                wo.completeItem(jobId, number(items.get(0), "job_service_id"), "Rửa sạch", tech1User);
                wo.completeItem(jobId, number(items.get(1), "job_service_id"), "Đánh bóng xong", tech1User);
                wo.submitQC(jobId, tech1User);

                Set<Integer> itemIds = new HashSet<>();
                for (Map<String, Object> it : items) itemIds.add(number(it, "job_service_id"));

                // Anti Self-QC: assigned tech cannot QC
                final int jid = jobId;
                assertThrows(IllegalArgumentException.class, () -> wo.qc(jid, tech1Staff, itemIds, itemIds, "Tự QC", tech1User));

                // Independent checker passes QC
                wo.qc(jobId, wo.actorStaffId(adminUser), itemIds, itemIds, "Đạt chuẩn", adminUser);
                assertEquals("COMPLETED", one(c, "SELECT status FROM assignments WHERE assignment_id=?", asg1).get("status"));
                assertEquals("COMPLETED", one(c, "SELECT status FROM assignments WHERE assignment_id=?", asg2).get("status"));
                assertEquals("ASSIGNED", one(c, "SELECT status FROM assignments WHERE assignment_id=?", asgUnused).get("status"),
                        "Unperformed stage without services must NOT be prematurely marked COMPLETED");

                // Notification dedup check
                String title = "Dedup-" + UUID.randomUUID().toString().substring(0, 8);
                assertTrue(notifDAO.create(adminUserId, title, "Nội dung 1"));
                assertFalse(notifDAO.create(adminUserId, title, "Nội dung 1"), "Duplicate notification within 5s should be suppressed");
                List<Map<String, Object>> notifs = rows(c, "SELECT notification_id FROM notifications WHERE user_id=? AND title=?", adminUserId, title);
                assertEquals(1, notifs.size());
                notifId = number(notifs.get(0), "notification_id");

                // MAX_ADVANCE_BOOKING_DAYS save/read check
                Map<String, String> cfgForm = new HashMap<>();
                cfgForm.put("action", "hours");
                cfgForm.put("opening", opsDAO.settings().get("OPENING_TIME"));
                cfgForm.put("closing", opsDAO.settings().get("CLOSING_TIME"));
                cfgForm.put("buffer", opsDAO.settings().get("BUFFER_MINUTES"));
                cfgForm.put("interval", opsDAO.settings().get("SLOT_INTERVAL_MINUTES"));
                cfgForm.put("maxAdvanceDays", "21");
                opsDAO.save(cfgForm, false);
                assertEquals("21", opsDAO.settings().get("MAX_ADVANCE_BOOKING_DAYS"));
            } finally {
                execute(c, "UPDATE operating_settings SET setting_value=? WHERE setting_key='MAX_ADVANCE_BOOKING_DAYS'", origMaxDays);
                if (notifId > 0) execute(c, "DELETE FROM notifications WHERE notification_id=?", notifId);
                if (jobId > 0) {
                    execute(c, "DELETE FROM quality_checks WHERE job_id=?", jobId);
                    execute(c, "DELETE FROM job_card_services WHERE job_id=?", jobId);
                    execute(c, "DELETE FROM vehicle_inspections WHERE job_id=?", jobId);
                    execute(c, "DELETE FROM job_cards WHERE job_id=?", jobId);
                }
                if (bookingId > 0) {
                    execute(c, "DELETE FROM booking_history WHERE booking_id=?", bookingId);
                    execute(c, "DELETE FROM assignments WHERE booking_id=?", bookingId);
                    execute(c, "DELETE FROM booking_services WHERE booking_id=?", bookingId);
                    execute(c, "DELETE FROM bookings WHERE booking_id=?", bookingId);
                }
                if (washBay != null) execute(c, "UPDATE service_bays SET status='AVAILABLE' WHERE bay_id=? AND status='OCCUPIED'", washBay.get("bay_id"));
                if (detBay != null) execute(c, "UPDATE service_bays SET status='AVAILABLE' WHERE bay_id=? AND status='OCCUPIED'", detBay.get("bay_id"));
            }
        }
    }
}
