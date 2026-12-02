package com.carcare.dal;
import com.carcare.model.QualityCheck;
import java.sql.*;
import java.util.*;
import static com.carcare.dal.JobDAO.*;

/** Read access to audit records. Mutations belong to WorkOrderService transactions. */
public class QualityCheckDAO extends DBContext {
    public QualityCheck findById(int id) {
        try(Connection c=getConnection()) {
            List<Map<String,Object>> found=rows(c,"SELECT * FROM quality_checks WHERE qc_id=?",id);
            return found.isEmpty()?null:map(found.get(0));
        } catch(SQLException e) {throw new IllegalStateException("Không thể đọc dữ liệu",e);}
    }
    public List<QualityCheck> findAll() {
        try(Connection c=getConnection()) {
            List<QualityCheck> found=new ArrayList<>();
            for(Map<String,Object> row:rows(c,"SELECT * FROM quality_checks ORDER BY qc_id DESC")) found.add(map(row));
            return found;
        } catch(SQLException e) {throw new IllegalStateException("Không thể đọc dữ liệu",e);}
    }
    private QualityCheck map(Map<String,Object> row) {
        QualityCheck item=new QualityCheck();
        item.setQcId(number(row,"qc_id"));
        item.setJobId(number(row,"job_id"));
        item.setCheckerId(number(row,"checker_id"));
        item.setStatus((String)row.get("status"));
        item.setChecklistResult((String)row.get("checklist_result"));
        item.setNotes((String)row.get("notes"));
        if(row.get("checked_at") instanceof Timestamp t) item.setCheckedAt(t.toLocalDateTime());
        else if(row.get("checked_at") instanceof java.time.LocalDateTime t) item.setCheckedAt(t);
        return item;
    }
    public boolean insert(QualityCheck item) {throw new UnsupportedOperationException("Use WorkOrderService with the authenticated user");}
    public boolean update(QualityCheck item) {throw new UnsupportedOperationException("Use WorkOrderService with the authenticated user");}
    public boolean delete(int id) {throw new UnsupportedOperationException("Audit records cannot be deleted");}
}
