package com.carcare.service;

import com.carcare.dal.DBContext;
import com.carcare.model.User;
import com.carcare.model.enums.BookingStatus;
import com.carcare.util.BusinessRuleValidator;
import static com.carcare.dal.JobDAO.*;
import static com.carcare.service.WorkOrderRules.*;
import java.sql.*;
import java.util.*;
import java.math.BigDecimal;

/** All mutations lock the booking/job and commit the complete transition atomically. */
public class WorkOrderService {
    @FunctionalInterface public interface Work<T> { T run(Connection c) throws SQLException; }
    public <T> T transaction(Work<T> work) throws SQLException {
        try(Connection c=DBContext.getConnection()) {
            c.setAutoCommit(false);
            try { T result=work.run(c); c.commit(); return result; }
            catch(SQLException | RuntimeException e) { c.rollback(); throw e; }
        }
    }
    public boolean frontDesk(User u) { return u.hasRole("ADMIN") || u.hasRole("MANAGER") || u.hasRole("RECEPTIONIST"); }
    public boolean supervisor(User u) { return u.hasRole("ADMIN") || u.hasRole("MANAGER"); }
    private int staff(Connection c,int user) throws SQLException {
        return number(one(c,"SELECT staff_id FROM staff WHERE user_id=? AND status<>'OFF_DUTY'",user),"staff_id");
    }
    private void validStaff(Connection c,int id) throws SQLException {
        one(c,"SELECT staff_id FROM staff WHERE staff_id=? AND status<>'OFF_DUTY'",id);
    }
    public List<Map<String,Object>> staffList() throws SQLException {
        try(Connection c=DBContext.getConnection()) { return rows(c,"SELECT s.staff_id,u.full_name FROM staff s JOIN users u ON u.user_id=s.user_id WHERE s.status<>'OFF_DUTY' ORDER BY u.full_name"); }
    }
    public List<Map<String,Object>> serviceList() throws SQLException {
        try(Connection c=DBContext.getConnection()) { return rows(c,"SELECT service_id,service_name FROM services WHERE status='ACTIVE' ORDER BY service_name"); }
    }
    public List<Map<String,Object>> search(String query) throws SQLException {
        String term=text(query,50,false);
        try(Connection c=DBContext.getConnection()) {
            return rows(c,"SELECT b.*,v.license_plate,c.full_name,j.job_id FROM bookings b JOIN vehicles v ON v.vehicle_id=b.vehicle_id JOIN customers c ON c.customer_id=b.customer_id LEFT JOIN job_cards j ON j.booking_id=b.booking_id WHERE b.status IN ('CONFIRMED','CHECKED_IN','IN_PROGRESS') AND (b.booking_code LIKE ? OR v.license_plate LIKE ?) ORDER BY b.booking_time DESC LIMIT 100","%"+term+"%","%"+term+"%");
        }
    }
    private static final String JOB_SELECT="SELECT j.*,b.booking_code,b.status booking_status,b.customer_id,b.vehicle_id,v.license_plate,c.full_name,a.technician_id,a.bay_id,ba.bay_name,u.full_name technician_name FROM job_cards j JOIN bookings b ON b.booking_id=j.booking_id JOIN vehicles v ON v.vehicle_id=b.vehicle_id JOIN customers c ON c.customer_id=b.customer_id LEFT JOIN assignments a ON a.assignment_id=(SELECT MAX(al.assignment_id) FROM assignments al WHERE al.booking_id=j.booking_id AND al.status<>'REASSIGNED') LEFT JOIN service_bays ba ON ba.bay_id=a.bay_id LEFT JOIN staff s ON s.staff_id=a.technician_id LEFT JOIN users u ON u.user_id=s.user_id ";
    public List<Map<String,Object>> jobs(User user) throws SQLException {
        try(Connection c=DBContext.getConnection()) {
            if(frontDesk(user)) return rows(c,JOB_SELECT+" ORDER BY j.job_id DESC LIMIT 200");
            require(user.hasRole("TECHNICIAN"),"Bạn không có quyền xem công việc.");
            // Read the latest live assignment even before the first start action synchronizes job_cards.
            return rows(c,JOB_SELECT+" WHERE EXISTS (SELECT 1 FROM assignments ax JOIN staff sx ON sx.staff_id=ax.technician_id WHERE ax.booking_id=j.booking_id AND sx.user_id=? AND ax.status<>'REASSIGNED' AND ax.assignment_id=(SELECT MAX(ay.assignment_id) FROM assignments ay WHERE ay.booking_id=j.booking_id AND ay.status<>'REASSIGNED')) ORDER BY j.job_id DESC",user.getUserId());
        }
    }
    private Map<String,Object> lockJob(Connection c,int job) throws SQLException {
        return one(c,"SELECT j.*,b.status booking_status,b.customer_id FROM job_cards j JOIN bookings b ON b.booking_id=j.booking_id WHERE j.job_id=? FOR UPDATE",job);
    }
    private Map<String,Object> assignment(Connection c,Map<String,Object> job) throws SQLException {
        return one(c,"SELECT * FROM assignments WHERE booking_id=? AND status<>'REASSIGNED' ORDER BY assignment_id DESC LIMIT 1 FOR UPDATE",job.get("booking_id"));
    }
    private void assigned(Connection c,Map<String,Object> job,User u) throws SQLException {
        Map<String,Object> a=assignment(c,job);
        require(supervisor(u) || (u.hasRole("TECHNICIAN") && number(a,"technician_id")==staff(c,u.getUserId())),"Bạn không được phân công công việc này.");
        execute(c,"UPDATE job_cards SET assignment_id=? WHERE job_id=?",a.get("assignment_id"),job.get("job_id"));
    }
    private void visible(Connection c,Map<String,Object> job,User user) throws SQLException {
        if(frontDesk(user)) return;
        if(user.hasRole("CUSTOMER")) {
            one(c,"SELECT customer_id FROM customers WHERE customer_id=? AND user_id=?",job.get("customer_id"),user.getUserId()); return;
        }
        Map<String,Object> a=one(c,"SELECT a.technician_id FROM assignments a WHERE a.booking_id=? AND a.status<>'REASSIGNED' ORDER BY a.assignment_id DESC LIMIT 1",job.get("booking_id"));
        require(user.hasRole("TECHNICIAN") && number(a,"technician_id")==staff(c,user.getUserId()),"Bạn không được phân công công việc này.");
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
        try(Connection c=DBContext.getConnection()) { return rows(c,"SELECT p.* FROM inspection_photos p JOIN vehicle_inspections i ON i.inspection_id=p.inspection_id WHERE i.job_id=?",job); }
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
    public int checkIn(int booking,int inspector,int odo,String fuel,String exterior,String belongings,List<String> photos,User user) throws SQLException {
        require(frontDesk(user),"Chỉ bộ phận tiếp nhận được check-in."); intake(odo,fuel);
        String condition=text(exterior,5000,true), goods=text(belongings,2000,false);
        return transaction(c->{
            Map<String,Object> b=one(c,"SELECT * FROM bookings WHERE booking_id=? FOR UPDATE",booking);
            require("CONFIRMED".equals(b.get("status")),"Chỉ tiếp nhận lịch đã xác nhận và chưa check-in.");
            require(rows(c,"SELECT job_id FROM job_cards WHERE booking_id=?",booking).isEmpty(),"Lịch đã có thẻ công việc.");
            require(!rows(c,"SELECT booking_service_id FROM booking_services WHERE booking_id=?",booking).isEmpty(),"Lịch chưa có hạng mục dịch vụ.");
            validStaff(c,inspector);
            int job=insertKey(c,"INSERT INTO job_cards(booking_id,status) VALUES (?,'CREATED')",booking);
            List<Map<String,Object>> assigned=rows(c,"SELECT assignment_id FROM assignments WHERE booking_id=? AND status<>'REASSIGNED' ORDER BY assignment_id DESC LIMIT 1",booking);
            if(!assigned.isEmpty()) execute(c,"UPDATE job_cards SET assignment_id=? WHERE job_id=?",assigned.get(0).get("assignment_id"),job);
            int inspection=insertKey(c,"INSERT INTO vehicle_inspections(job_id,inspector_id,odometer_km,fuel_level,exterior_condition,belongings) VALUES (?,?,?,?,?,?)",job,inspector,odo,fuel,condition,goods);
            for(String path:photos) execute(c,"INSERT INTO inspection_photos(inspection_id,photo_url) VALUES (?,?)",inspection,path);
            execute(c,"INSERT INTO job_card_services(job_id,service_id,booking_service_id,final_price) SELECT ?,service_id,booking_service_id,price FROM booking_services WHERE booking_id=?",job,booking);
            execute(c,"UPDATE bookings SET status='CHECKED_IN' WHERE booking_id=?",booking);
            execute(c,"INSERT INTO booking_history(booking_id,previous_status,new_status,changed_by,comment) VALUES (?,'CONFIRMED','CHECKED_IN',?,'Vehicle received with inspection')",booking,user.getUserId());
            return job;
        });
    }
    public void addPhotos(int job,List<String> paths,User user) throws SQLException {
        require(!paths.isEmpty(),"Vui lòng chọn ảnh.");
        transaction(c->{ Map<String,Object> j=lockJob(c,job);
            require(!Set.of("QC_PASSED","DONE").contains(j.get("status")),"Công việc đã nghiệm thu.");
            if(!frontDesk(user)) assigned(c,j,user);
            Map<String,Object> i=one(c,"SELECT inspection_id FROM vehicle_inspections WHERE job_id=? ORDER BY inspection_id DESC LIMIT 1",job);
            for(String path:paths) execute(c,"INSERT INTO inspection_photos(inspection_id,photo_url) VALUES (?,?)",i.get("inspection_id"),path);
            return null;
        });
    }
    public void start(int job,User user) throws SQLException {
        transaction(c->{ Map<String,Object> j=lockJob(c,job); assigned(c,j,user);
            boolean checked=!rows(c,"SELECT inspection_id FROM vehicle_inspections WHERE job_id=?",job).isEmpty();
            require(BusinessRuleValidator.canStartJob(BookingStatus.valueOf((String)j.get("booking_status")),checked),"Xe chưa được tiếp nhận hợp lệ.");
            require(Set.of("CREATED","INSPECTING").contains(j.get("status")),"Trạng thái không cho phép bắt đầu.");
            execute(c,"UPDATE job_cards SET status='IN_SERVICE',start_time=COALESCE(start_time,NOW()) WHERE job_id=?",job);
            execute(c,"UPDATE bookings SET status='IN_PROGRESS' WHERE booking_id=?",j.get("booking_id"));
            execute(c,"UPDATE assignments SET status='IN_PROGRESS' WHERE assignment_id=?",assignment(c,j).get("assignment_id")); return null;
        });
    }
    public void completeItem(int job,int item,String result,User user) throws SQLException {
        String note=text(result,4000,true);
        transaction(c->{ Map<String,Object> j=lockJob(c,job); assigned(c,j,user);
            require("IN_SERVICE".equals(j.get("status")),"Cần bắt đầu công việc trước khi cập nhật.");
            Map<String,Object> line=one(c,"SELECT x.*,r.customer_approved FROM job_card_services x LEFT JOIN additional_service_requests r ON r.request_id=x.additional_request_id WHERE x.job_service_id=? AND x.job_id=? FOR UPDATE",item,job);
            require(!"COMPLETED".equals(line.get("status")),"Hạng mục đã hoàn thành.");
            require(line.get("additional_request_id")==null || "APPROVED".equals(line.get("customer_approved")),"Dịch vụ phát sinh chưa được duyệt.");
            execute(c,"UPDATE job_card_services SET status='COMPLETED',result=?,completed_at=NOW() WHERE job_service_id=?",note,item); return null;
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
    public void propose(int job,int service,String reason,BigDecimal cost,User user) throws SQLException {
        String note=text(reason,4000,true); price(cost.toPlainString());
        transaction(c->{ Map<String,Object> j=lockJob(c,job); assigned(c,j,user);
            require(Set.of("CREATED","INSPECTING","IN_SERVICE").contains(j.get("status")),"Không thể đề xuất ở trạng thái này.");
            one(c,"SELECT service_id FROM services WHERE service_id=? AND status='ACTIVE'",service);
            require(rows(c,"SELECT request_id FROM additional_service_requests WHERE job_id=? AND service_id=? AND customer_approved<>'REJECTED'",job,service).isEmpty(),"Dịch vụ đã được đề xuất.");
            execute(c,"INSERT INTO additional_service_requests(job_id,service_id,reason,estimated_cost) VALUES (?,?,?,?)",job,service,note,cost); return null;
        });
    }
    public void approve(int request,boolean approved,User user) throws SQLException {
        require(user.hasRole("CUSTOMER"),"Chỉ khách hàng được quyết định dịch vụ phát sinh.");
        transaction(c->{ Map<String,Object> ref=one(c,"SELECT job_id FROM additional_service_requests WHERE request_id=?",request);
            Map<String,Object> j=lockJob(c,number(ref,"job_id"));
            one(c,"SELECT customer_id FROM customers WHERE customer_id=? AND user_id=?",j.get("customer_id"),user.getUserId());
            Map<String,Object> r=one(c,"SELECT * FROM additional_service_requests WHERE request_id=? FOR UPDATE",request);
            require("PENDING".equals(r.get("customer_approved")),"Yêu cầu đã được phản hồi.");
            require(Set.of("CREATED","INSPECTING","IN_SERVICE").contains(j.get("status")),"Công việc không còn nhận dịch vụ phát sinh.");
            execute(c,"UPDATE additional_service_requests SET customer_approved=?,approval_time=NOW() WHERE request_id=?",approved?"APPROVED":"REJECTED",request);
            if(approved) execute(c,"INSERT INTO job_card_services(job_id,service_id,additional_request_id,final_price) VALUES (?,?,?,?)",j.get("job_id"),r.get("service_id"),request,r.get("estimated_cost"));
            return null;
        });
    }
    public void qc(int job,int checker,Set<Integer> passed,Set<Integer> reviewed,String notes,User user) throws SQLException {
        String note=text(notes,4000,false);
        transaction(c->{ Map<String,Object> j=lockJob(c,job);
            require(supervisor(user) || user.hasRole("TECHNICIAN"),"Bạn không có quyền kiểm định.");
            if(!supervisor(user)) { assigned(c,j,user); require(checker==staff(c,user.getUserId()),"Sai nhân sự kiểm định."); }
            validStaff(c,checker);
            require("QC_PENDING".equals(j.get("status")),"Chỉ kiểm định công việc đang chờ QC.");
            List<Map<String,Object>> lines=rows(c,"SELECT x.*,s.service_name FROM job_card_services x JOIN services s ON s.service_id=x.service_id WHERE x.job_id=? FOR UPDATE",job);
            Set<Integer> ids=new HashSet<>(); for(Map<String,Object> line:lines) { ids.add(number(line,"job_service_id")); require("COMPLETED".equals(line.get("status")),"Hạng mục chưa hoàn thành."); }
            require(!ids.isEmpty() && ids.equals(reviewed) && ids.containsAll(passed),"Phải kiểm định đầy đủ từng hạng mục.");
            boolean ok=passed.equals(ids); require(ok || !note.isBlank(),"Ghi rõ lý do cần làm lại.");
            StringBuilder checklist=new StringBuilder();
            for(Map<String,Object> line:lines) {
                int id=number(line,"job_service_id"); boolean pass=passed.contains(id);
                checklist.append(id).append(" | ").append(line.get("service_name")).append(" | ").append(pass?"PASSED":"REWORK_REQUIRED").append('\n');
                if(!pass) execute(c,"UPDATE job_card_services SET status='PENDING',completed_at=NULL WHERE job_service_id=?",id);
            }
            execute(c,"INSERT INTO quality_checks(job_id,checker_id,status,checklist_result,notes) VALUES (?,?,?,?,?)",job,checker,ok?"PASSED":"REWORK_REQUIRED",checklist.toString(),note);
            execute(c,"UPDATE job_cards SET status=?,completed_time=? WHERE job_id=?",ok?"QC_PASSED":"IN_SERVICE",ok?new Timestamp(System.currentTimeMillis()):null,job);
            if(ok) execute(c,"UPDATE assignments SET status='COMPLETED',actual_end_time=NOW() WHERE assignment_id=?",assignment(c,j).get("assignment_id"));
            return null;
        });
    }
    /** Payment module integration: completed, approved, priced lines after the latest successful QC. */
    public List<Map<String,Object>> handoverForInvoice(int booking) throws SQLException {
        return transaction(c->{
            Map<String,Object> j=one(c,"SELECT * FROM job_cards WHERE booking_id=? FOR UPDATE",booking);
            Map<String,Object> q=one(c,"SELECT status FROM quality_checks WHERE job_id=? ORDER BY qc_id DESC LIMIT 1",j.get("job_id"));
            require(BusinessRuleValidator.canGenerateInvoice(
                com.carcare.model.enums.JobCardStatus.valueOf((String)j.get("status")),
                com.carcare.model.enums.QualityCheckStatus.valueOf((String)q.get("status"))),"Chỉ bàn giao thanh toán khi QC đã đạt.");
            require(rows(c,"SELECT job_service_id FROM job_card_services WHERE job_id=? AND status<>'COMPLETED'",j.get("job_id")).isEmpty(),"Còn hạng mục chưa hoàn thành.");
            return rows(c,"SELECT x.*,s.service_name FROM job_card_services x JOIN services s ON s.service_id=x.service_id LEFT JOIN additional_service_requests r ON r.request_id=x.additional_request_id WHERE x.job_id=? AND x.status='COMPLETED' AND (x.additional_request_id IS NULL OR r.customer_approved='APPROVED') ORDER BY x.job_service_id",j.get("job_id"));
        });
    }

}
