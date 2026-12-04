package com.carcare.dal;

import com.carcare.model.User;
import com.carcare.service.AuditLogService;
import com.carcare.service.OperatingRules;
import jakarta.servlet.http.HttpServletRequest;
import java.sql.*;
import java.time.*;
import java.util.*;

/** JDBC operations; all writes are transactional and serialize on the settings row. */
public class OperationsDAO extends DBContext {
    private final AuditLogService auditLogService = new AuditLogService();
    private List<Map<String,Object>> rows(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement p=c.prepareStatement(sql)) {
            for(int i=0;i<args.length;i++) p.setObject(i+1,args[i]);
            try(ResultSet r=p.executeQuery()) {
                List<Map<String,Object>> result=new ArrayList<>();
                while(r.next()) {
                    Map<String,Object> row=new LinkedHashMap<>();
                    for(int i=1;i<=r.getMetaData().getColumnCount();i++) row.put(r.getMetaData().getColumnLabel(i),r.getObject(i));
                    result.add(row);
                }
                return result;
            }
        }
    }
    public List<Map<String,Object>> list(String type) throws SQLException {
        String sql=switch(type) {
            case "technicians" -> "SELECT s.staff_id, u.full_name FROM staff s JOIN users u ON u.user_id=s.user_id WHERE u.status='ACTIVE' AND EXISTS (SELECT 1 FROM user_roles ur JOIN roles r ON r.role_id=ur.role_id WHERE ur.user_id=u.user_id AND r.role_name='TECHNICIAN') ORDER BY u.full_name";
            case "staffProfiles" -> "SELECT s.staff_id, s.employee_id, s.user_id, u.full_name, u.phone, u.email, u.status AS user_status, "
                    + "r.role_name, COALESCE(NULLIF(s.position,''), e.position) AS position, s.experience_level, "
                    + "s.status AS manual_status, e.employee_code, "
                    + "(SELECT COUNT(*) FROM assignments a WHERE a.technician_id=s.staff_id AND a.status='IN_PROGRESS') AS active_jobs, "
                    + "(SELECT COUNT(*) FROM assignments a WHERE a.technician_id=s.staff_id AND a.status='ASSIGNED') AS assigned_jobs "
                    + "FROM staff s JOIN users u ON u.user_id=s.user_id "
                    + "LEFT JOIN employees e ON e.employee_id=s.employee_id "
                    + "LEFT JOIN roles r ON r.role_id=u.role_id ORDER BY u.full_name";
            case "services" -> "SELECT service_id, service_name FROM services WHERE status='ACTIVE' ORDER BY service_name";
            case "shifts" -> "SELECT w.*,u.full_name FROM work_shifts w JOIN staff s ON s.staff_id=w.staff_id JOIN users u ON u.user_id=s.user_id ORDER BY w.shift_date DESC,w.start_time,u.full_name";
            case "skills" -> "SELECT t.*,u.full_name,v.service_name FROM technician_skills t JOIN staff s ON s.staff_id=t.staff_id JOIN users u ON u.user_id=s.user_id JOIN services v ON v.service_id=t.service_id ORDER BY u.full_name,v.service_name";
            case "holidays" -> "SELECT * FROM holiday_schedules ORDER BY holiday_date";
            default -> throw new IllegalArgumentException("Danh mục không hợp lệ.");
        };
        try(Connection c=getConnection()) { return rows(c,sql); }
    }
    public Map<String,String> settings() throws SQLException {
        try(Connection c=getConnection()) { return settings(c); }
    }
    private Map<String,String> settings(Connection c) throws SQLException {
        Map<String,String> result=new HashMap<>();
        for(Map<String,Object> r:rows(c,"SELECT setting_key,setting_value FROM operating_settings"))
            result.put(r.get("setting_key").toString(),r.get("setting_value").toString());
        if(!result.keySet().containsAll(List.of("OPENING_TIME","CLOSING_TIME","BUFFER_MINUTES","SLOT_INTERVAL_MINUTES")))
            throw new SQLException("Missing operating_settings configuration; initialize DB with 01_schema.sql and 02_seed_data.sql.");
        return result;
    }
    private void execute(Connection c,String sql,Object...args) throws SQLException {
        try(PreparedStatement p=c.prepareStatement(sql)) {
            for(int i=0;i<args.length;i++) p.setObject(i+1,args[i]);
            if(p.executeUpdate()==0) throw new IllegalArgumentException("Dữ liệu không tồn tại hoặc đã được thay đổi. Vui lòng tải lại trang.");
        }
    }
    public void save(Map<String,String> f, boolean staffPage) throws SQLException {
        save(f, staffPage, null, null);
    }

    /**
     * Lưu cấu hình vận hành, ca làm việc hoặc kỹ năng KTV trong 1 transaction.
     * Khóa bản ghi OPENING_TIME bằng UPDLOCK, HOLDLOCK để tránh xung đột khi lập ca trùng hoặc đổi giờ mở cửa đồng thời.
     */
    public void save(Map<String,String> f, boolean staffPage, User actor, HttpServletRequest req) throws SQLException {
        String requestedAction=f.getOrDefault("action", "");
        List<String> required=switch(requestedAction) {
            case "shift" -> List.of("staffId","date","start","end","status");
            case "skill" -> List.of("staffId","serviceId","level");
            case "staffProfile" -> List.of("id","position","experienceLevel","status");
            case "hours" -> List.of("opening","closing","buffer","interval");
            case "holiday" -> List.of("date","name");
            case "deleteShift", "deleteSkill", "deleteHoliday" -> List.of("id");
            default -> throw new IllegalArgumentException("Thao tác không hợp lệ.");
        };
        for(String key:required) if(f.get(key)==null || f.get(key).isBlank())
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ các trường bắt buộc.");
        try(Connection c=getConnection()) {
            c.setAutoCommit(false);
            try {
                if(rows(c,"SELECT setting_id FROM operating_settings WITH (UPDLOCK, HOLDLOCK) WHERE setting_key='OPENING_TIME'").isEmpty())
                    throw new SQLException("Missing operating_settings row.");
                String action=f.get("action");
                int id=number(f.getOrDefault("id","0"));
                if(staffPage) saveStaff(c,f,action,id,actor,req); else saveSettings(c,f,action,id,actor,req);
                c.commit();
            } catch(SQLException|RuntimeException e) { c.rollback(); throw e; }
        }
    }
    private void saveStaff(Connection c,Map<String,String> f,String action,int id,User actor,HttpServletRequest req) throws SQLException {
        if("deleteShift".equals(action)) {
            List<Map<String,Object>> oldRows = rows(c, "SELECT * FROM work_shifts WITH (UPDLOCK, HOLDLOCK) WHERE shift_id=?", id);
            if (oldRows.isEmpty()) throw new IllegalArgumentException("Không tìm thấy ca làm việc.");
            requireShiftWithoutAssignments(c, id);
            execute(c,"DELETE FROM work_shifts WHERE shift_id=?",id);
            Map<String,Object> old = oldRows.get(0);
            auditLogService.recordSuccess(c, req, actor, "OPERATIONS", "SHIFT_DELETE", "SHIFT", id,
                    "Xóa ca làm việc #" + id,
                    AuditLogService.mapOf("staffId", old.get("staff_id"), "shiftDate", String.valueOf(old.get("shift_date")),
                            "startTime", String.valueOf(old.get("start_time")), "endTime", String.valueOf(old.get("end_time")), "status", old.get("status")),
                    null);
            return;
        }
        if("deleteSkill".equals(action)) {
            List<Map<String,Object>> oldRows = rows(c, "SELECT * FROM technician_skills WITH (UPDLOCK, HOLDLOCK) WHERE skill_id=?", id);
            execute(c,"DELETE FROM technician_skills WHERE skill_id=?",id);
            Map<String,Object> old = oldRows.isEmpty() ? null : oldRows.get(0);
            auditLogService.recordSuccess(c, req, actor, "OPERATIONS", "SKILL_DELETE", "SKILL", id,
                    "Xóa kỹ năng #" + id,
                    old == null ? null : AuditLogService.mapOf("staffId", old.get("staff_id"), "serviceId", old.get("service_id"), "proficiencyLevel", old.get("proficiency_level")),
                    null);
            return;
        }
        if("staffProfile".equals(action)) {
            if (id <= 0) throw new IllegalArgumentException("Mã nhân sự không hợp lệ.");
            String position = f.get("position").trim();
            String exp = f.get("experienceLevel").trim();
            String status = f.get("status").trim();
            if (position.length() > 100 || exp.length() > 100) {
                throw new IllegalArgumentException("Chức danh và cấp bậc tối đa 100 ký tự.");
            }
            if (!List.of("AVAILABLE", "OFF_DUTY").contains(status)) {
                throw new IllegalArgumentException("Trạng thái thủ công chỉ chấp nhận Sẵn sàng (AVAILABLE) hoặc Nghỉ (OFF_DUTY).");
            }
            List<Map<String,Object>> oldRows = rows(c, "SELECT staff_id, employee_id, position, experience_level, status FROM staff WITH (UPDLOCK, HOLDLOCK) WHERE staff_id=?", id);
            if (oldRows.isEmpty()) throw new IllegalArgumentException("Không tìm thấy hồ sơ nhân sự.");
            if ("OFF_DUTY".equals(status) && !rows(c, "SELECT TOP (1) assignment_id FROM assignments WHERE technician_id=? AND status='IN_PROGRESS'", id).isEmpty()) {
                throw new IllegalArgumentException("Nhân sự đang trực tiếp thi công công đoạn (IN_PROGRESS), không thể chuyển sang Nghỉ.");
            }
            Map<String,Object> old = oldRows.get(0);
            execute(c, "UPDATE staff SET position=?, experience_level=?, status=? WHERE staff_id=?", position, exp, status, id);
            Object empId = old.get("employee_id");
            if (empId != null) {
                execute(c, "UPDATE employees SET position=?, updated_at=CURRENT_TIMESTAMP WHERE employee_id=?", position, empId);
            }
            auditLogService.recordSuccess(c, req, actor, "OPERATIONS", "STAFF_PROFILE_UPDATE", "STAFF", id,
                    "Cập nhật hồ sơ nhân sự #" + id + " (" + status + ")",
                    AuditLogService.mapOf("position", old.get("position"), "experienceLevel", old.get("experience_level"), "status", old.get("status")),
                    AuditLogService.mapOf("position", position, "experienceLevel", exp, "status", status));
            return;
        }
        if(!List.of("shift","skill").contains(action)) throw new IllegalArgumentException("Thao tác không hợp lệ.");
        int staff=number(f.get("staffId"));
        if(rows(c,"SELECT s.staff_id FROM staff s JOIN users u ON u.user_id=s.user_id WHERE s.staff_id=? AND u.status='ACTIVE' AND EXISTS (SELECT 1 FROM user_roles ur JOIN roles r ON r.role_id=ur.role_id WHERE ur.user_id=u.user_id AND r.role_name='TECHNICIAN')",staff).isEmpty())
            throw new IllegalArgumentException("Vui lòng chọn kỹ thuật viên đang hoạt động.");
        if("skill".equals(action)) {
            int service=number(f.get("serviceId"));
            String level=f.get("level");
            if(!List.of("BEGINNER","INTERMEDIATE","ADVANCED","EXPERT").contains(level)) throw new IllegalArgumentException("Trình độ không hợp lệ.");
            if(rows(c,"SELECT service_id FROM services WHERE service_id=? AND status='ACTIVE'",service).isEmpty()) throw new IllegalArgumentException("Dịch vụ không hoạt động.");
            if(!rows(c,"SELECT skill_id FROM technician_skills WHERE staff_id=? AND service_id=? AND skill_id<>?",staff,service,id).isEmpty()) throw new IllegalArgumentException("Kỹ năng đã tồn tại. Hãy sửa trình độ ở dòng tương ứng.");
            Map<String,Object> newMap = AuditLogService.mapOf("staffId", staff, "serviceId", service, "proficiencyLevel", level);
            if(id==0) {
                int createdId = JobDAO.insertKey(c, "INSERT INTO technician_skills(staff_id,service_id,proficiency_level) VALUES(?,?,?)",staff,service,level);
                auditLogService.recordSuccess(c, req, actor, "OPERATIONS", "SKILL_ASSIGN", "SKILL", createdId,
                        "Phân kỹ năng NV#" + staff + " -> DV#" + service, null, newMap);
            } else {
                List<Map<String,Object>> oldRows = rows(c, "SELECT * FROM technician_skills WITH (UPDLOCK, HOLDLOCK) WHERE skill_id=?", id);
                execute(c,"UPDATE technician_skills SET staff_id=?,service_id=?,proficiency_level=? WHERE skill_id=?",staff,service,level,id);
                Map<String,Object> old = oldRows.isEmpty() ? null : oldRows.get(0);
                auditLogService.recordSuccess(c, req, actor, "OPERATIONS", "SKILL_UPDATE", "SKILL", id,
                        "Cập nhật kỹ năng NV#" + staff + " -> DV#" + service,
                        old == null ? null : AuditLogService.mapOf("staffId", old.get("staff_id"), "serviceId", old.get("service_id"), "proficiencyLevel", old.get("proficiency_level")),
                        newMap);
            }
        } else {
            LocalDate date=LocalDate.parse(f.get("date"));
            LocalTime start=LocalTime.parse(f.get("start")),end=LocalTime.parse(f.get("end"));
            String status=f.get("status");
            if(!List.of("SCHEDULED","ATTENDED","ABSENT").contains(status)) throw new IllegalArgumentException("Trạng thái ca không hợp lệ.");
            Map<String,String> cfg=settings(c);
            OperatingRules.shift(start,end,LocalTime.parse(cfg.get("OPENING_TIME")),LocalTime.parse(cfg.get("CLOSING_TIME")),!rows(c,"SELECT holiday_id FROM holiday_schedules WHERE holiday_date=? AND is_closed=1",date).isEmpty());
            if(!"ABSENT".equals(status) && !rows(c,"SELECT shift_id FROM work_shifts WHERE staff_id=? AND shift_date=? AND status<>'ABSENT' AND shift_id<>? AND start_time<? AND end_time>?",staff,date,id,end,start).isEmpty())
                throw new IllegalArgumentException("Ca bị trùng với ca làm việc khác của kỹ thuật viên.");
            Map<String,Object> newMap = AuditLogService.mapOf("staffId", staff, "shiftDate", date.toString(),
                    "startTime", start.toString(), "endTime", end.toString(), "status", status);
            if(id==0) {
                int createdId = JobDAO.insertKey(c, "INSERT INTO work_shifts(staff_id,shift_date,start_time,end_time,status) VALUES(?,?,?,?,?)",staff,date,start,end,status);
                auditLogService.recordSuccess(c, req, actor, "OPERATIONS", "SHIFT_ASSIGN", "SHIFT", createdId,
                        "Phân ca NV#" + staff + " ngày " + date, null, newMap);
            } else {
                List<Map<String,Object>> oldRows = rows(c, "SELECT * FROM work_shifts WITH (UPDLOCK, HOLDLOCK) WHERE shift_id=?", id);
                if (oldRows.isEmpty()) throw new IllegalArgumentException("Không tìm thấy ca làm việc.");
                if ("ABSENT".equals(status)) requireShiftWithoutAssignments(c, id);
                execute(c,"UPDATE work_shifts SET staff_id=?,shift_date=?,start_time=?,end_time=?,status=? WHERE shift_id=?",staff,date,start,end,status,id);
                Map<String,Object> old = oldRows.get(0);
                auditLogService.recordSuccess(c, req, actor, "OPERATIONS", "SHIFT_UPDATE", "SHIFT", id,
                        "Cập nhật ca NV#" + staff + " ngày " + date,
                        AuditLogService.mapOf("staffId", old.get("staff_id"), "shiftDate", String.valueOf(old.get("shift_date")),
                                "startTime", String.valueOf(old.get("start_time")), "endTime", String.valueOf(old.get("end_time")), "status", old.get("status")),
                        newMap);
            }
        }
    }
    private void requireShiftWithoutAssignments(Connection c, int id) throws SQLException {
        if (!rows(c, "SELECT a.assignment_id FROM assignments a JOIN work_shifts w"
                + " ON a.technician_id=w.staff_id WHERE w.shift_id=? AND a.status<>'REASSIGNED'"
                + " AND a.start_time<DATEADD(second, DATEDIFF(second, CAST('00:00:00' AS time), w.end_time), CAST(w.shift_date AS datetime2))"
                + " AND a.estimated_end_time>DATEADD(second, DATEDIFF(second, CAST('00:00:00' AS time), w.start_time), CAST(w.shift_date AS datetime2))", id).isEmpty())
            throw new IllegalArgumentException("Ca làm việc đã có phân công. Vui lòng xử lý phân công trước.");
    }
    private void saveSettings(Connection c,Map<String,String> f,String action,int id,User actor,HttpServletRequest req) throws SQLException {
        if("hours".equals(action)) {
            Map<String,String> oldCfg = settings(c);
            LocalTime opening=LocalTime.parse(f.get("opening")),closing=LocalTime.parse(f.get("closing"));
            int buffer=number(f.get("buffer")),interval=number(f.get("interval"));
            String rawAdv = f.get("maxAdvanceDays");
            int maxAdvance = (rawAdv == null || rawAdv.isBlank())
                    ? number(oldCfg.getOrDefault("MAX_ADVANCE_BOOKING_DAYS", "30"))
                    : number(rawAdv);
            OperatingRules.hours(opening,closing,buffer,interval);
            OperatingRules.advanceDays(maxAdvance);
            if(!rows(c,"SELECT shift_id FROM work_shifts WHERE shift_date>=CAST(CURRENT_TIMESTAMP AS date) AND status<>'ABSENT' AND (start_time<? OR end_time>?)",opening,closing).isEmpty())
                throw new IllegalArgumentException("Giờ mới nằm ngoài ca đã lập. Hãy điều chỉnh các ca hiện tại/tương lai trước.");
            String[] keys={"OPENING_TIME","CLOSING_TIME","BUFFER_MINUTES","SLOT_INTERVAL_MINUTES"};
            String[] values={opening.toString(),closing.toString(),""+buffer,""+interval};
            for(int i=0;i<keys.length;i++) execute(c,"UPDATE operating_settings SET setting_value=? WHERE setting_key=?",values[i],keys[i]);
            try (PreparedStatement ps = c.prepareStatement(
                    "MERGE operating_settings WITH (HOLDLOCK) AS target "
                    + "USING (VALUES ('MAX_ADVANCE_BOOKING_DAYS', ?)) AS source(setting_key, setting_value) "
                    + "ON target.setting_key = source.setting_key "
                    + "WHEN MATCHED THEN UPDATE SET setting_value = source.setting_value "
                    + "WHEN NOT MATCHED THEN INSERT (setting_key, setting_value, description) "
                    + "VALUES (source.setting_key, source.setting_value, N'Số ngày tối đa khách hàng được đặt lịch trước');")) {
                ps.setString(1, String.valueOf(maxAdvance));
                ps.executeUpdate();
            }
            auditLogService.recordSuccess(c, req, actor, "OPERATIONS", "SETTINGS_UPDATE", "SETTINGS", "OPERATING_HOURS",
                    "Cập nhật giờ vận hành xưởng",
                    AuditLogService.mapOf("opening", oldCfg.get("OPENING_TIME"), "closing", oldCfg.get("CLOSING_TIME"),
                            "buffer", oldCfg.get("BUFFER_MINUTES"), "interval", oldCfg.get("SLOT_INTERVAL_MINUTES"),
                            "maxAdvanceDays", oldCfg.getOrDefault("MAX_ADVANCE_BOOKING_DAYS", "30")),
                    AuditLogService.mapOf("opening", opening.toString(), "closing", closing.toString(),
                            "buffer", buffer, "interval", interval, "maxAdvanceDays", maxAdvance));
        } else if("holiday".equals(action)) {
            LocalDate date=LocalDate.parse(f.get("date"));
            String name=f.getOrDefault("name","").trim();
            if(name.isEmpty()||name.length()>100) throw new IllegalArgumentException("Tên ngày nghỉ phải có từ 1 đến 100 ký tự.");
            if(!rows(c,"SELECT shift_id FROM work_shifts WHERE shift_date=? AND status<>'ABSENT'",date).isEmpty()) throw new IllegalArgumentException("Ngày này đã có ca làm việc. Hãy điều chỉnh ca trước khi đặt ngày nghỉ.");
            execute(c,"MERGE holiday_schedules WITH (HOLDLOCK) AS target "
                    + "USING (VALUES (CAST(? AS date), ?)) AS source(holiday_date, holiday_name) "
                    + "ON target.holiday_date = source.holiday_date "
                    + "WHEN MATCHED THEN UPDATE SET holiday_name = source.holiday_name, is_closed = 1 "
                    + "WHEN NOT MATCHED THEN INSERT (holiday_date, holiday_name, is_closed) "
                    + "VALUES (source.holiday_date, source.holiday_name, 1);",date,name);
            auditLogService.recordSuccess(c, req, actor, "OPERATIONS", "HOLIDAY_SAVE", "HOLIDAY", date.toString(),
                    name + " (" + date + ")", null, AuditLogService.mapOf("holidayDate", date.toString(), "holidayName", name, "isClosed", true));
        } else if("deleteHoliday".equals(action)) {
            List<Map<String,Object>> oldRows = rows(c, "SELECT * FROM holiday_schedules WITH (UPDLOCK, HOLDLOCK) WHERE holiday_id=?", id);
            execute(c,"DELETE FROM holiday_schedules WHERE holiday_id=?",id);
            Map<String,Object> old = oldRows.isEmpty() ? null : oldRows.get(0);
            auditLogService.recordSuccess(c, req, actor, "OPERATIONS", "HOLIDAY_DELETE", "HOLIDAY", id,
                    old == null ? "Xóa ngày nghỉ #" + id : String.valueOf(old.get("holiday_name")),
                    old == null ? null : AuditLogService.mapOf("holidayDate", String.valueOf(old.get("holiday_date")), "holidayName", old.get("holiday_name")),
                    null);
        } else throw new IllegalArgumentException("Thao tác không hợp lệ.");
    }
    private int number(String value) {
        try { int n=Integer.parseInt(value); if(n<0) throw new NumberFormatException(); return n; }
        catch(Exception e) { throw new IllegalArgumentException("Giá trị số không hợp lệ."); }
    }
}
