package com.carcare.dal;
import com.carcare.model.AdditionalServiceRequest;
import java.sql.*;
import java.util.*;
import static com.carcare.dal.JobDAO.*;

/** Read access to audit records. Mutations belong to WorkOrderService transactions. */
public class AdditionalServiceDAO extends DBContext {
    public AdditionalServiceRequest findById(int id) {
        try(Connection c=getConnection()) {
            List<Map<String,Object>> found=rows(c,"SELECT * FROM additional_service_requests WHERE request_id=?",id);
            return found.isEmpty()?null:map(found.get(0));
        } catch(SQLException e) {throw new IllegalStateException("Không thể đọc dữ liệu",e);}
    }
    public List<AdditionalServiceRequest> findAll() {
        try(Connection c=getConnection()) {
            List<AdditionalServiceRequest> found=new ArrayList<>();
            for(Map<String,Object> row:rows(c,"SELECT * FROM additional_service_requests ORDER BY request_id DESC")) found.add(map(row));
            return found;
        } catch(SQLException e) {throw new IllegalStateException("Không thể đọc dữ liệu",e);}
    }
    private AdditionalServiceRequest map(Map<String,Object> row) {
        AdditionalServiceRequest item=new AdditionalServiceRequest();
        item.setRequestId(number(row,"request_id"));
        item.setJobId(number(row,"job_id"));
        item.setServiceId(number(row,"service_id"));
        item.setReason((String)row.get("reason"));
        item.setEstimatedCost((java.math.BigDecimal)row.get("estimated_cost"));
        item.setCustomerApproved((String)row.get("customer_approved"));
        if(row.get("approval_time") instanceof Timestamp t) item.setApprovalTime(t.toLocalDateTime());
        else if(row.get("approval_time") instanceof java.time.LocalDateTime t) item.setApprovalTime(t);
        if(row.get("created_at") instanceof Timestamp t) item.setCreatedAt(t.toLocalDateTime());
        else if(row.get("created_at") instanceof java.time.LocalDateTime t) item.setCreatedAt(t);
        return item;
    }
    public boolean insert(AdditionalServiceRequest item) {throw new UnsupportedOperationException("Use WorkOrderService with the authenticated user");}
    public boolean update(AdditionalServiceRequest item) {throw new UnsupportedOperationException("Use WorkOrderService with the authenticated user");}
    public boolean delete(int id) {throw new UnsupportedOperationException("Audit records cannot be deleted");}
}
