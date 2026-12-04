package com.carcare.service;

import com.carcare.dal.DBContext;
import com.carcare.model.User;
import com.carcare.model.enums.BookingStatus;
import com.carcare.util.BusinessRuleValidator;
import com.carcare.util.SecurityUtil;
import static com.carcare.dal.JobDAO.*;
import static com.carcare.service.WorkOrderRules.*;
import java.sql.*;
import java.util.*;
import java.math.BigDecimal;

/**
 * Service điều phối vòng đời Thẻ công việc (Job Card):
 * tiếp nhận xe (Check-in), thi công hạng mục, dịch vụ phát sinh, kiểm định QC và bàn giao thanh toán.
 * Mọi thao tác cập nhật đều chạy trong transaction và khóa bản ghi bằng UPDLOCK, HOLDLOCK để đảm bảo nhất quán.
 */
public class WorkOrderService {
    @FunctionalInterface public interface Work<T> { T run(Connection c) throws SQLException; }

    /** Bao bọc toàn bộ thao tác thay đổi dữ liệu trong 1 JDBC transaction, tự động rollback nếu có lỗi. */
    public <T> T transaction(Work<T> work) throws SQLException {
        try(Connection c=DBContext.getConnection()) {
            c.setAutoCommit(false);
            try { T result=work.run(c); c.commit(); return result; }
            catch(SQLException | RuntimeException e) { c.rollback(); throw e; }
        }
    }
    public boolean frontDesk(User u) { return SecurityUtil.isFrontDesk(u); }
    public boolean supervisor(User u) { return u.hasRole("ADMIN") || u.hasRole("MANAGER"); }
    private int staff(Connection c,int user) throws SQLException {
        return number(one(c,"SELECT s.staff_id FROM staff s JOIN users u ON u.user_id=s.user_id WHERE s.user_id=? AND s.status<>'OFF_DUTY' AND u.status='ACTIVE'",user),"staff_id");
    }
    private void validStaff(Connection c,int id) throws SQLException {
        one(c,"SELECT s.staff_id FROM staff s JOIN users u ON u.user_id=s.user_id WHERE s.staff_id=? AND s.status<>'OFF_DUTY' AND u.status='ACTIVE'",id);
    }
    public List<Map<String,Object>> staffList() throws SQLException {
        try(Connection c=DBContext.getConnection()) { return rows(c,"SELECT s.staff_id,s.user_id,u.full_name FROM staff s JOIN users u ON u.user_id=s.user_id WHERE s.status<>'OFF_DUTY' AND u.status='ACTIVE' ORDER BY u.full_name"); }
    }
    public List<Map<String,Object>> serviceList() throws SQLException {
        try(Connection c=DBContext.getConnection()) { return rows(c,"SELECT service_id,service_name FROM services WHERE status='ACTIVE' ORDER BY service_name"); }
    }
    public List<Map<String,Object>> search(String query) throws SQLException {
        String term=text(query,50,false);
        try(Connection c=DBContext.getConnection()) {
            return rows(c,"SELECT b.*,v.license_plate,c.full_name,j.job_id FROM bookings b JOIN vehicles v ON v.vehicle_id=b.vehicle_id JOIN customers c ON c.customer_id=b.customer_id LEFT JOIN job_cards j ON j.booking_id=b.booking_id WHERE b.status IN ('CONFIRMED','CHECKED_IN','IN_PROGRESS') AND (b.booking_code LIKE ? OR v.license_plate LIKE ?) ORDER BY b.booking_time DESC OFFSET 0 ROWS FETCH NEXT 100 ROWS ONLY","%"+term+"%","%"+term+"%");
        }
    }
    private static final String JOB_SELECT="SELECT j.*,b.booking_code,b.status booking_status,b.customer_id,b.vehicle_id,v.license_plate,c.full_name,a.technician_id,a.bay_id,ba.bay_name,u.full_name technician_name,"
            +"(SELECT COUNT(*) FROM assignments ax WHERE ax.booking_id=j.booking_id AND ax.status<>'REASSIGNED') stage_count,"
            +"(SELECT COUNT(*) FROM vehicle_inspections vi WHERE vi.job_id=j.job_id) inspection_count,"
            +"(SELECT COUNT(*) FROM inspection_photos ip JOIN vehicle_inspections vi2 ON vi2.inspection_id=ip.inspection_id WHERE vi2.job_id=j.job_id AND (ip.caption IS NULL OR ip.caption NOT LIKE '[AFTER]%')) before_photo_count,"
            +"(SELECT COUNT(*) FROM inspection_photos ip2 JOIN vehicle_inspections vi3 ON vi3.inspection_id=ip2.inspection_id WHERE vi3.job_id=j.job_id AND ip2.caption LIKE '[AFTER]%') after_photo_count,"
            +"(SELECT COUNT(*) FROM additional_service_requests ar WHERE ar.job_id=j.job_id AND ar.customer_approved='PENDING') pending_additional_count,"
            +"(SELECT COUNT(*) FROM additional_service_requests ar2 WHERE ar2.job_id=j.job_id) total_additional_count,"
            +"(SELECT qc.status FROM quality_checks qc WHERE qc.job_id=j.job_id ORDER BY qc.qc_id DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) latest_qc_status "
            +"FROM job_cards j JOIN bookings b ON b.booking_id=j.booking_id JOIN vehicles v ON v.vehicle_id=b.vehicle_id JOIN customers c ON c.customer_id=b.customer_id "
            +"LEFT JOIN assignments a ON a.assignment_id=(SELECT al.assignment_id FROM assignments al WHERE al.booking_id=j.booking_id AND al.status<>'REASSIGNED' ORDER BY CASE WHEN al.status='IN_PROGRESS' THEN 0 WHEN al.status='ASSIGNED' THEN 1 ELSE 2 END, al.start_time ASC, al.assignment_id ASC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) "
            +"LEFT JOIN service_bays ba ON ba.bay_id=a.bay_id LEFT JOIN staff s ON s.staff_id=a.technician_id LEFT JOIN users u ON u.user_id=s.user_id ";

    public List<Map<String,Object>> jobs(User user) throws SQLException {
        return jobsByRoute(user, "/jobs", null);
    }

    public List<Map<String,Object>> jobsByRoute(User user, String routePath, String statusFilter) throws SQLException {
        try(Connection c=DBContext.getConnection()) {
            boolean isFront = frontDesk(user);
            if(!isFront) require(user.hasRole("TECHNICIAN"),"Bạn không có quyền xem công việc.");
            StringBuilder where = new StringBuilder(" WHERE 1=1 ");
            List<Object> params = new ArrayList<>();
            if(!isFront) {
                if("/quality-checks".equals(routePath)) {
                    where.append(" AND (j.status='QC_PENDING' OR EXISTS (SELECT 1 FROM assignments ax JOIN staff sx ON sx.staff_id=ax.technician_id WHERE ax.booking_id=j.booking_id AND sx.user_id=? AND ax.status<>'REASSIGNED')) ");
                    params.add(user.getUserId());
                } else {
                    where.append(" AND EXISTS (SELECT 1 FROM assignments ax JOIN staff sx ON sx.staff_id=ax.technician_id WHERE ax.booking_id=j.booking_id AND sx.user_id=? AND ax.status<>'REASSIGNED') ");
                    params.add(user.getUserId());
                }
            }
            if("/additional-services".equals(routePath) && (statusFilter == null || statusFilter.isBlank())) {
                where.append(" AND (EXISTS (SELECT 1 FROM additional_service_requests arx WHERE arx.job_id=j.job_id) OR j.status IN ('CREATED','INSPECTING','IN_SERVICE')) ");
            } else if("/quality-checks".equals(routePath) && (statusFilter == null || statusFilter.isBlank())) {
                where.append(" AND (j.status IN ('QC_PENDING','QC_PASSED','DONE') OR EXISTS (SELECT 1 FROM quality_checks qcx WHERE qcx.job_id=j.job_id)) ");
            }
            if(statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter)) {
                if("REWORK_REQUIRED".equalsIgnoreCase(statusFilter)) {
                    where.append(" AND EXISTS (SELECT 1 FROM quality_checks qcr WHERE qcr.job_id=j.job_id AND qcr.qc_id=(SELECT MAX(qc2.qc_id) FROM quality_checks qc2 WHERE qc2.job_id=j.job_id) AND qcr.status='REWORK_REQUIRED') ");
                } else {
                    where.append(" AND j.status=? ");
                    params.add(statusFilter.trim().toUpperCase(Locale.ROOT));
                }
            }
            String orderBy = "/quality-checks".equals(routePath)
                    ? " ORDER BY CASE WHEN j.status='QC_PENDING' THEN 0 ELSE 1 END, j.job_id DESC OFFSET 0 ROWS FETCH NEXT 200 ROWS ONLY"
                    : ("/additional-services".equals(routePath)
                        ? " ORDER BY pending_additional_count DESC, j.job_id DESC OFFSET 0 ROWS FETCH NEXT 200 ROWS ONLY"
                        : " ORDER BY j.job_id DESC OFFSET 0 ROWS FETCH NEXT 200 ROWS ONLY");
            return rows(c, JOB_SELECT + where + orderBy, params.toArray());
        }
    }
    private Map<String,Object> lockJob(Connection c,int job) throws SQLException {
        return one(c,"SELECT j.*,b.status booking_status,b.customer_id FROM job_cards j WITH (UPDLOCK, HOLDLOCK) JOIN bookings b WITH (UPDLOCK, HOLDLOCK) ON b.booking_id=j.booking_id WHERE j.job_id=?",job);
    }
    private List<Map<String,Object>> activeAssignments(Connection c,Object bookingId) throws SQLException {
        return rows(c,"SELECT a.*,sb.bay_type,sb.bay_name,u.full_name technician_name FROM assignments a WITH (UPDLOCK, HOLDLOCK) JOIN service_bays sb WITH (UPDLOCK, HOLDLOCK) ON sb.bay_id=a.bay_id JOIN staff s WITH (UPDLOCK, HOLDLOCK) ON s.staff_id=a.technician_id JOIN users u WITH (UPDLOCK, HOLDLOCK) ON u.user_id=s.user_id WHERE a.booking_id=? AND a.status<>'REASSIGNED' ORDER BY a.start_time ASC, a.assignment_id ASC",bookingId);
    }
    private List<Map<String,Object>> assigned(Connection c,Map<String,Object> job,User u) throws SQLException {
        List<Map<String,Object>> asgs=activeAssignments(c,job.get("booking_id"));
        require(!asgs.isEmpty(),"Công việc chưa được phân công khoang và kỹ thuật viên.");
        if(!supervisor(u)) {
            require(u.hasRole("TECHNICIAN"),"Bạn không được phân công công việc này.");
            int selfStaff=staff(c,u.getUserId());
            boolean match=asgs.stream().anyMatch(a->number(a,"technician_id")==selfStaff);
            require(match,"Bạn không được phân công công việc này.");
        }
        Object currentAsgId=job.get("assignment_id");
        boolean linkedActive=currentAsgId!=null && asgs.stream().anyMatch(a->a.get("assignment_id").equals(currentAsgId));
        if(!linkedActive) execute(c,"UPDATE job_cards SET assignment_id=? WHERE job_id=?",asgs.get(0).get("assignment_id"),job.get("job_id"));
        return asgs;
    }
    private void visible(Connection c,Map<String,Object> job,User user) throws SQLException {
        if(frontDesk(user)) return;
        if(user.hasRole("CUSTOMER")) {
            one(c,"SELECT customer_id FROM customers WHERE customer_id=? AND user_id=?",job.get("customer_id"),user.getUserId()); return;
        }
        require(user.hasRole("TECHNICIAN"),"Bạn không được phân công công việc này.");
        if("QC_PENDING".equals(job.get("status"))) return;
        int selfStaff=staff(c,user.getUserId());
        List<Map<String,Object>> asgs=rows(c,"SELECT a.technician_id FROM assignments a WHERE a.booking_id=? AND a.status<>'REASSIGNED'",job.get("booking_id"));
        boolean match=asgs.stream().anyMatch(a->number(a,"technician_id")==selfStaff);
        require(match,"Bạn không được phân công công việc này.");
    }
    public List<Map<String,Object>> assignments(int job,User user) throws SQLException {
        Map<String,Object> j=detail(job,user);
        try(Connection c=DBContext.getConnection()) {
            return rows(c,"SELECT a.*,sb.bay_name,sb.bay_type,u.full_name technician_name FROM assignments a JOIN service_bays sb ON sb.bay_id=a.bay_id JOIN staff s ON s.staff_id=a.technician_id JOIN users u ON u.user_id=s.user_id WHERE a.booking_id=? AND a.status<>'REASSIGNED' ORDER BY a.start_time ASC, a.assignment_id ASC",j.get("booking_id"));
        }
    }
    public Map<String,Object> detail(int job,User user) throws SQLException {
        return transaction(c->{ Map<String,Object> locked=lockJob(c,job); visible(c,locked,user); return one(c,JOB_SELECT+" WHERE j.job_id=?",job); });
    }
    public List<Map<String,Object>> items(int job,User user) throws SQLException {
        detail(job,user);
        try(Connection c=DBContext.getConnection()) { return rows(c,"SELECT x.*,s.service_name FROM job_card_services x JOIN services s ON s.service_id=x.service_id WHERE x.job_id=? ORDER BY x.job_service_id",job); }
    }
    public List<Map<String,Object>> inspections(int job,User user) throws SQLException {
        detail(job,user);
        try(Connection c=DBContext.getConnection()) { return rows(c,"SELECT i.*,u.full_name inspector_name FROM vehicle_inspections i JOIN staff s ON s.staff_id=i.inspector_id JOIN users u ON u.user_id=s.user_id WHERE i.job_id=? ORDER BY i.inspection_id",job); }
    }
    public List<Map<String,Object>> photos(int job,User user) throws SQLException {
        detail(job,user);
        try(Connection c=DBContext.getConnection()) {
            List<Map<String,Object>> list=rows(c,"SELECT p.* FROM inspection_photos p JOIN vehicle_inspections i ON i.inspection_id=p.inspection_id WHERE i.job_id=? ORDER BY p.photo_id",job);
            for(Map<String,Object> row:list) {
                String rawCaption=row.get("caption")==null?"":String.valueOf(row.get("caption")).trim();
                String stage="BEFORE";
                String clean=rawCaption;
                if(rawCaption.startsWith("[AFTER]")) {
                    stage="AFTER";
                    clean=rawCaption.substring(7).trim();
                } else if(rawCaption.startsWith("[BEFORE]")) {
                    stage="BEFORE";
                    clean=rawCaption.substring(8).trim();
                }
                row.put("photo_stage",stage);
                row.put("caption_text",clean);
            }
            return list;
        }
    }
    public Map<String,Object> photo(int id,User user) throws SQLException {
        try(Connection c=DBContext.getConnection()) {
            Map<String,Object> p=one(c,"SELECT p.*,i.job_id FROM inspection_photos p JOIN vehicle_inspections i ON i.inspection_id=p.inspection_id WHERE p.photo_id=?",id);
            visible(c,one(c,"SELECT j.*,b.customer_id FROM job_cards j JOIN bookings b ON b.booking_id=j.booking_id WHERE j.job_id=?",p.get("job_id")),user); return p;
        }
    }
    public List<Map<String,Object>> requests(int job,User user) throws SQLException {
        detail(job,user);
        try(Connection c=DBContext.getConnection()) { return rows(c,"SELECT r.*,s.service_name FROM additional_service_requests r JOIN services s ON s.service_id=r.service_id WHERE r.job_id=? ORDER BY r.request_id DESC",job); }
    }
    public List<Map<String,Object>> customerRequests(User user) throws SQLException {
        try(Connection c=DBContext.getConnection()) { return rows(c,"SELECT r.*,s.service_name,b.booking_code,v.license_plate FROM additional_service_requests r JOIN services s ON s.service_id=r.service_id JOIN job_cards j ON j.job_id=r.job_id JOIN bookings b ON b.booking_id=j.booking_id JOIN customers cu ON cu.customer_id=b.customer_id JOIN vehicles v ON v.vehicle_id=b.vehicle_id WHERE cu.user_id=? ORDER BY r.request_id DESC",user.getUserId()); }
    }
    public List<Map<String,Object>> quality(int job,User user) throws SQLException {
        detail(job,user);
        try(Connection c=DBContext.getConnection()) { return rows(c,"SELECT q.*,u.full_name checker_name FROM quality_checks q JOIN staff s ON s.staff_id=q.checker_id JOIN users u ON u.user_id=s.user_id WHERE q.job_id=? ORDER BY q.qc_id DESC",job); }
    }
    /** Chuẩn hóa nhãn BEFORE/AFTER và chú thích lưu vào inspection_photos.caption. */
    public static String formatPhotoCaption(String stage, String caption) {
        String cleanStage = "AFTER".equalsIgnoreCase(stage) ? "AFTER" : "BEFORE";
        String cleanText = text(caption, 200, false).replaceAll("^\\[(BEFORE|AFTER)\\]\\s*", "");
        return cleanText.isEmpty() ? "[" + cleanStage + "]" : "[" + cleanStage + "] " + cleanText;
    }

    /** Tiếp nhận xe (Check-in): khóa lịch CONFIRMED, mở Job Card, lưu biên bản/ảnh và chép các hạng mục dịch vụ ban đầu. */
    public int checkIn(int booking,int inspector,int odo,String fuel,String exterior,String belongings,List<String> photos,User user) throws SQLException {
        return checkIn(booking, inspector, odo, fuel, exterior, belongings, photos, "BEFORE", null, user);
    }

    /** Tiếp nhận xe (Check-in) kèm phân loại ảnh BEFORE/AFTER và chú thích ảnh. */
    public int checkIn(int booking,int inspector,int odo,String fuel,String exterior,String belongings,List<String> photos,String photoStage,String photoCaption,User user) throws SQLException {
        require(frontDesk(user),"Chỉ bộ phận tiếp nhận được check-in."); intake(odo,fuel);
        String condition=text(exterior,5000,true), goods=text(belongings,2000,false);
        String storedCaption=formatPhotoCaption(photoStage, photoCaption);
        return transaction(c->{
            Map<String,Object> b=one(c,"SELECT * FROM bookings WITH (UPDLOCK, HOLDLOCK) WHERE booking_id=?",booking);
            require("CONFIRMED".equals(b.get("status")),"Chỉ tiếp nhận lịch đã xác nhận và chưa check-in.");
            require(rows(c,"SELECT job_id FROM job_cards WHERE booking_id=?",booking).isEmpty(),"Lịch đã có thẻ công việc.");
            require(!rows(c,"SELECT booking_service_id FROM booking_services WHERE booking_id=?",booking).isEmpty(),"Lịch chưa có hạng mục dịch vụ.");
            validStaff(c,inspector);
            int job=insertKey(c,"INSERT INTO job_cards(booking_id,status) VALUES (?,'CREATED')",booking);
            List<Map<String,Object>> assigned=rows(c,"SELECT assignment_id FROM assignments WHERE booking_id=? AND status<>'REASSIGNED' ORDER BY start_time ASC, assignment_id ASC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY",booking);
            if(!assigned.isEmpty()) execute(c,"UPDATE job_cards SET assignment_id=? WHERE job_id=?",assigned.get(0).get("assignment_id"),job);
            int inspection=insertKey(c,"INSERT INTO vehicle_inspections(job_id,inspector_id,odometer_km,fuel_level,exterior_condition,belongings) VALUES (?,?,?,?,?,?)",job,inspector,odo,fuel,condition,goods);
            for(String path:photos) execute(c,"INSERT INTO inspection_photos(inspection_id,photo_url,caption) VALUES (?,?,?)",inspection,path,storedCaption);
            execute(c,"INSERT INTO job_card_services(job_id,service_id,booking_service_id,final_price) SELECT ?,service_id,booking_service_id,price FROM booking_services WHERE booking_id=?",job,booking);
            execute(c,"UPDATE bookings SET status='CHECKED_IN' WHERE booking_id=?",booking);
            execute(c,"INSERT INTO booking_history(booking_id,previous_status,new_status,changed_by,comment) VALUES (?,'CONFIRMED','CHECKED_IN',?,'Tiếp nhận xe và lập biên bản kiểm tra')",booking,user.getUserId());
            return job;
        });
    }
    public void addPhotos(int job,List<String> paths,User user) throws SQLException {
        addPhotos(job, paths, "BEFORE", null, user);
    }
    public void addPhotos(int job,List<String> paths,String photoStage,String photoCaption,User user) throws SQLException {
        require(!paths.isEmpty(),"Vui lòng chọn ảnh.");
        String storedCaption=formatPhotoCaption(photoStage, photoCaption);
        transaction(c->{ Map<String,Object> j=lockJob(c,job);
            require(!Set.of("QC_PASSED","DONE").contains(j.get("status")),"Công việc đã nghiệm thu.");
            if(!frontDesk(user)) assigned(c,j,user);
            Map<String,Object> i=one(c,"SELECT inspection_id FROM vehicle_inspections WHERE job_id=? ORDER BY inspection_id DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY",job);
            for(String path:paths) execute(c,"INSERT INTO inspection_photos(inspection_id,photo_url,caption) VALUES (?,?,?)",i.get("inspection_id"),path,storedCaption);
            return null;
        });
    }
    public void start(int job,User user) throws SQLException {
        transaction(c->{ Map<String,Object> j=lockJob(c,job); List<Map<String,Object>> asgs=assigned(c,j,user);
            boolean checked=!rows(c,"SELECT inspection_id FROM vehicle_inspections WHERE job_id=?",job).isEmpty();
            require(BusinessRuleValidator.canStartJob(BookingStatus.valueOf((String)j.get("booking_status")),checked),"Xe chưa được tiếp nhận hợp lệ.");
            String jobStatus=String.valueOf(j.get("status"));
            require(Set.of("CREATED","INSPECTING","IN_SERVICE").contains(jobStatus),"Trạng thái không cho phép bắt đầu.");
            Map<String,Object> stageToStart=null;
            if(!supervisor(user)) {
                int selfStaff=staff(c,user.getUserId());
                stageToStart=asgs.stream().filter(a->number(a,"technician_id")==selfStaff && "ASSIGNED".equals(a.get("status"))).findFirst().orElse(null);
            } else {
                stageToStart=asgs.stream().filter(a->"ASSIGNED".equals(a.get("status"))).findFirst().orElse(null);
            }
            if("IN_SERVICE".equals(jobStatus)) {
                require(stageToStart!=null,"Công đoạn hiện tại đã được bắt đầu hoặc hoàn tất.");
            }
            if(!"IN_SERVICE".equals(jobStatus)) {
                execute(c,"UPDATE job_cards SET status='IN_SERVICE',start_time=COALESCE(start_time,CURRENT_TIMESTAMP) WHERE job_id=?",job);
            }
            if(!"IN_PROGRESS".equals(j.get("booking_status"))) {
                execute(c,"UPDATE bookings SET status='IN_PROGRESS' WHERE booking_id=?",j.get("booking_id"));
                execute(c,"INSERT INTO booking_history(booking_id,previous_status,new_status,changed_by,comment) VALUES (?,?,?,?,?)",j.get("booking_id"),j.get("booking_status"),"IN_PROGRESS",user.getUserId(),"Kỹ thuật viên bắt đầu thi công Job Card #"+job);
            }
            if(stageToStart!=null) {
                execute(c,"UPDATE assignments SET status='IN_PROGRESS' WHERE assignment_id=? AND status='ASSIGNED'",stageToStart.get("assignment_id"));
                execute(c,"UPDATE service_bays SET status='OCCUPIED' WHERE bay_id=? AND status='AVAILABLE'",stageToStart.get("bay_id"));
            }
            return null;
        });
    }
    public void completeItem(int job,int item,String result,User user) throws SQLException {
        String note=text(result,4000,true);
        transaction(c->{ Map<String,Object> j=lockJob(c,job); List<Map<String,Object>> asgs=assigned(c,j,user);
            require("IN_SERVICE".equals(j.get("status")),"Cần bắt đầu công việc trước khi cập nhật.");
            Map<String,Object> line=one(c,"SELECT x.*,r.customer_approved,UPPER(COALESCE(s.bay_type,'WASHING')) bay_type FROM job_card_services x WITH (UPDLOCK, HOLDLOCK) JOIN services s WITH (UPDLOCK, HOLDLOCK) ON s.service_id=x.service_id LEFT JOIN additional_service_requests r WITH (UPDLOCK, HOLDLOCK) ON r.request_id=x.additional_request_id WHERE x.job_service_id=? AND x.job_id=?",item,job);
            require(!"COMPLETED".equals(line.get("status")),"Hạng mục đã hoàn thành.");
            require(line.get("additional_request_id")==null || "APPROVED".equals(line.get("customer_approved")),"Dịch vụ phát sinh chưa được duyệt.");
            String itemBayType=String.valueOf(line.get("bay_type"));
            List<Map<String,Object>> stageAsgs=asgs.stream().filter(a->itemBayType.equalsIgnoreCase(String.valueOf(a.get("bay_type")))).toList();
            if(!supervisor(user) && !stageAsgs.isEmpty()) {
                int selfStaff=staff(c,user.getUserId());
                require(stageAsgs.stream().anyMatch(a->number(a,"technician_id")==selfStaff),"Hạng mục thuộc công đoạn "+itemBayType+" do kỹ thuật viên khác phụ trách.");
            }
            for(Map<String,Object> sa:stageAsgs) {
                if("ASSIGNED".equals(sa.get("status"))) {
                    execute(c,"UPDATE assignments SET status='IN_PROGRESS' WHERE assignment_id=?",sa.get("assignment_id"));
                    execute(c,"UPDATE service_bays SET status='OCCUPIED' WHERE bay_id=? AND status='AVAILABLE'",sa.get("bay_id"));
                }
            }
            execute(c,"UPDATE job_card_services SET status='COMPLETED',result=?,completed_at=CURRENT_TIMESTAMP WHERE job_service_id=?",note,item);
            // Nếu toàn bộ hạng mục thuộc công đoạn bay_type này đã hoàn thành và không còn phát sinh PENDING, đóng công đoạn đó và giải phóng khoang
            boolean stageRemaining=!rows(c,"SELECT x.job_service_id FROM job_card_services x JOIN services s ON s.service_id=x.service_id WHERE x.job_id=? AND UPPER(COALESCE(s.bay_type,'WASHING'))=? AND x.status<>'COMPLETED'",job,itemBayType).isEmpty();
            boolean stagePendingReq=!rows(c,"SELECT r.request_id FROM additional_service_requests r JOIN services s ON s.service_id=r.service_id WHERE r.job_id=? AND UPPER(COALESCE(s.bay_type,'WASHING'))=? AND r.customer_approved='PENDING'",job,itemBayType).isEmpty();
            if(!stageRemaining && !stagePendingReq) {
                for(Map<String,Object> sa:stageAsgs) {
                    execute(c,"UPDATE assignments SET status='COMPLETED',actual_end_time=COALESCE(actual_end_time,CURRENT_TIMESTAMP) WHERE assignment_id=? AND status='IN_PROGRESS'",sa.get("assignment_id"));
                    execute(c,"UPDATE service_bays SET status='AVAILABLE' WHERE service_bays.bay_id=? AND service_bays.status='OCCUPIED' AND NOT EXISTS (SELECT 1 FROM assignments a2 WHERE a2.bay_id=service_bays.bay_id AND a2.status='IN_PROGRESS')",sa.get("bay_id"));
                }
            }
            return null;
        });
    }
    public void submitQC(int job,User user) throws SQLException {
        transaction(c->{ Map<String,Object> j=lockJob(c,job); assigned(c,j,user);
            require("IN_SERVICE".equals(j.get("status")),"Chỉ gửi QC khi đang thi công.");
            require(!rows(c,"SELECT job_service_id FROM job_card_services WHERE job_id=?",job).isEmpty(),"Chưa có hạng mục.");
            require(rows(c,"SELECT job_service_id FROM job_card_services WHERE job_id=? AND status<>'COMPLETED'",job).isEmpty(),"Còn hạng mục chưa hoàn thành.");
            require(rows(c,"SELECT request_id FROM additional_service_requests WHERE job_id=? AND customer_approved='PENDING'",job).isEmpty(),"Còn dịch vụ phát sinh chờ khách hàng phản hồi.");
            execute(c,"UPDATE job_cards SET status='QC_PENDING' WHERE job_id=?",job); return null;
        });
    }
    /** Kỹ thuật viên đề xuất dịch vụ phát sinh trong quá trình thi công (chờ khách phê duyệt trước khi tính tiền). */
    public void propose(int job,int service,String reason,BigDecimal cost,User user) throws SQLException {
        String note=text(reason,4000,true); price(cost.toPlainString());
        transaction(c->{ Map<String,Object> j=lockJob(c,job); assigned(c,j,user);
            require(Set.of("CREATED","INSPECTING","IN_SERVICE").contains(j.get("status")),"Không thể đề xuất ở trạng thái này.");
            one(c,"SELECT service_id FROM services WHERE service_id=? AND status='ACTIVE'",service);
            require(rows(c,"SELECT request_id FROM additional_service_requests WHERE job_id=? AND service_id=? AND customer_approved<>'REJECTED'",job,service).isEmpty(),"Dịch vụ đã được đề xuất.");
            execute(c,"INSERT INTO additional_service_requests(job_id,service_id,reason,estimated_cost) VALUES (?,?,?,?)",job,service,note,cost); return null;
        });
    }

    /** Khách hàng phê duyệt hoặc từ chối dịch vụ phát sinh; chỉ khi APPROVED mới chốt giá và thêm vào job_card_services. */
    public void approve(int request,boolean approved,User user) throws SQLException {
        require(user.hasRole("CUSTOMER"),"Chỉ khách hàng được quyết định dịch vụ phát sinh.");
        transaction(c->{ Map<String,Object> ref=one(c,"SELECT job_id FROM additional_service_requests WHERE request_id=?",request);
            Map<String,Object> j=lockJob(c,number(ref,"job_id"));
            one(c,"SELECT customer_id FROM customers WHERE customer_id=? AND user_id=?",j.get("customer_id"),user.getUserId());
            Map<String,Object> r=one(c,"SELECT * FROM additional_service_requests WITH (UPDLOCK, HOLDLOCK) WHERE request_id=?",request);
            require("PENDING".equals(r.get("customer_approved")),"Yêu cầu đã được phản hồi.");
            require(Set.of("CREATED","INSPECTING","IN_SERVICE").contains(j.get("status")),"Công việc không còn nhận dịch vụ phát sinh.");
            execute(c,"UPDATE additional_service_requests SET customer_approved=?,approval_time=CURRENT_TIMESTAMP WHERE request_id=?",approved?"APPROVED":"REJECTED",request);
            if(approved) execute(c,"INSERT INTO job_card_services(job_id,service_id,additional_request_id,final_price) VALUES (?,?,?,?)",j.get("job_id"),r.get("service_id"),request,r.get("estimated_cost"));
            return null;
        });
    }

    /**
     * Kiểm định chất lượng (QC): cấm KTV trực tiếp thi công tự nghiệm thu (chống Self-QC).
     * Nếu tất cả hạng mục đạt -> QC_PASSED; nếu có hạng mục không đạt -> trả về IN_SERVICE để làm lại.
     */
    public void qc(int job,int checker,Set<Integer> passed,Set<Integer> reviewed,String notes,User user) throws SQLException {
        String note=text(notes,4000,false);
        transaction(c->{ Map<String,Object> j=lockJob(c,job);
            require(supervisor(user) || user.hasRole("TECHNICIAN"),"Bạn không có quyền kiểm định.");
            List<Map<String,Object>> asgs=activeAssignments(c,j.get("booking_id"));
            Set<Integer> assignedTechs=new HashSet<>();
            for(Map<String,Object> a:asgs) assignedTechs.add(number(a,"technician_id"));
            if(!supervisor(user)) {
                int selfStaff=staff(c,user.getUserId());
                require(!assignedTechs.contains(selfStaff),"Kỹ thuật viên thi công không được tự kiểm định (Self-QC) công việc của mình.");
                require(checker==selfStaff,"Sai nhân sự kiểm định.");
            }
            require(!assignedTechs.contains(checker),"Người kiểm định chất lượng phải khác kỹ thuật viên trực tiếp thi công.");
            validStaff(c,checker);
            require("QC_PENDING".equals(j.get("status")),"Chỉ kiểm định công việc đang chờ QC.");
            List<Map<String,Object>> lines=rows(c,"SELECT x.*,s.service_name,UPPER(COALESCE(s.bay_type,'WASHING')) bay_type FROM job_card_services x WITH (UPDLOCK, HOLDLOCK) JOIN services s WITH (UPDLOCK, HOLDLOCK) ON s.service_id=x.service_id WHERE x.job_id=?",job);
            Set<Integer> ids=new HashSet<>();
            Set<String> completedBayTypes=new HashSet<>();
            Set<String> reworkBayTypes=new HashSet<>();
            for(Map<String,Object> line:lines) {
                ids.add(number(line,"job_service_id"));
                require("COMPLETED".equals(line.get("status")),"Hạng mục chưa hoàn thành.");
            }
            require(!ids.isEmpty() && ids.equals(reviewed) && ids.containsAll(passed),"Phải kiểm định đầy đủ từng hạng mục.");
            boolean ok=passed.equals(ids); require(ok || !note.isBlank(),"Ghi rõ lý do cần làm lại.");
            StringBuilder checklist=new StringBuilder();
            for(Map<String,Object> line:lines) {
                int id=number(line,"job_service_id"); boolean pass=passed.contains(id);
                String bt=String.valueOf(line.get("bay_type"));
                checklist.append(id).append(" | ").append(line.get("service_name")).append(" | ").append(pass?"PASSED":"REWORK_REQUIRED").append('\n');
                if(pass) completedBayTypes.add(bt);
                else {
                    reworkBayTypes.add(bt);
                    execute(c,"UPDATE job_card_services SET status='PENDING',completed_at=NULL WHERE job_service_id=?",id);
                }
            }
            execute(c,"INSERT INTO quality_checks(job_id,checker_id,status,checklist_result,notes) VALUES (?,?,?,?,?)",job,checker,ok?"PASSED":"REWORK_REQUIRED",checklist.toString(),note);
            execute(c,"UPDATE job_cards SET status=?,completed_time=? WHERE job_id=?",ok?"QC_PASSED":"IN_SERVICE",ok?new Timestamp(System.currentTimeMillis()):null,job);
            if(ok) {
                for(Map<String,Object> a:asgs) {
                    String st=String.valueOf(a.get("status"));
                    String bt=String.valueOf(a.get("bay_type")).toUpperCase();
                    if("IN_PROGRESS".equals(st) || ("ASSIGNED".equals(st) && completedBayTypes.contains(bt))) {
                        execute(c,"UPDATE assignments SET status='COMPLETED',actual_end_time=COALESCE(actual_end_time,CURRENT_TIMESTAMP) WHERE assignment_id=?",a.get("assignment_id"));
                    }
                    execute(c,"UPDATE service_bays SET status='AVAILABLE' WHERE service_bays.bay_id=? AND service_bays.status='OCCUPIED' AND NOT EXISTS (SELECT 1 FROM assignments a2 WHERE a2.bay_id=service_bays.bay_id AND a2.status='IN_PROGRESS')",a.get("bay_id"));
                }
            } else {
                for(Map<String,Object> a:asgs) {
                    String bt=String.valueOf(a.get("bay_type")).toUpperCase();
                    if(reworkBayTypes.contains(bt) && "COMPLETED".equals(a.get("status"))) {
                        execute(c,"UPDATE assignments SET status='IN_PROGRESS',actual_end_time=NULL WHERE assignment_id=?",a.get("assignment_id"));
                    }
                }
            }
            return null;
        });
    }
    /** Trả danh sách hạng mục đã hoàn thành và đã duyệt phát sinh sau khi đạt QC để lập hóa đơn. */
    public List<Map<String,Object>> handoverForInvoice(int booking) throws SQLException {
        return transaction(c->{
            Map<String,Object> j=one(c,"SELECT * FROM job_cards WITH (UPDLOCK, HOLDLOCK) WHERE booking_id=?",booking);
            Map<String,Object> q=one(c,"SELECT status FROM quality_checks WHERE job_id=? ORDER BY qc_id DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY",j.get("job_id"));
            require(BusinessRuleValidator.canGenerateInvoice(
                com.carcare.model.enums.JobCardStatus.valueOf((String)j.get("status")),
                com.carcare.model.enums.QualityCheckStatus.valueOf((String)q.get("status"))),"Chỉ bàn giao thanh toán khi QC đã đạt.");
            require(rows(c,"SELECT job_service_id FROM job_card_services WHERE job_id=? AND status<>'COMPLETED'",j.get("job_id")).isEmpty(),"Còn hạng mục chưa hoàn thành.");
            return rows(c,"SELECT x.*,s.service_name FROM job_card_services x JOIN services s ON s.service_id=x.service_id LEFT JOIN additional_service_requests r ON r.request_id=x.additional_request_id WHERE x.job_id=? AND x.status='COMPLETED' AND (x.additional_request_id IS NULL OR r.customer_approved='APPROVED') ORDER BY x.job_service_id",j.get("job_id"));
        });
    }

}
