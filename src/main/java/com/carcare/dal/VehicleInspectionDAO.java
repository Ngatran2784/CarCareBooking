package com.carcare.dal;
import com.carcare.model.VehicleInspection;
import java.sql.*;
import java.util.*;
import static com.carcare.dal.JobDAO.*;

/** Read access to audit records. Mutations belong to WorkOrderService transactions. */
public class VehicleInspectionDAO extends DBContext {
    public VehicleInspection findById(int id) {
        try(Connection c=getConnection()) {
            List<Map<String,Object>> found=rows(c,"SELECT * FROM vehicle_inspections WHERE inspection_id=?",id);
            return found.isEmpty()?null:map(found.get(0));
        } catch(SQLException e) {throw new IllegalStateException("Không thể đọc dữ liệu",e);}
    }
    public List<VehicleInspection> findAll() {
        try(Connection c=getConnection()) {
            List<VehicleInspection> found=new ArrayList<>();
            for(Map<String,Object> row:rows(c,"SELECT * FROM vehicle_inspections ORDER BY inspection_id DESC")) found.add(map(row));
            return found;
        } catch(SQLException e) {throw new IllegalStateException("Không thể đọc dữ liệu",e);}
    }
    private VehicleInspection map(Map<String,Object> row) {
        VehicleInspection item=new VehicleInspection();
        item.setInspectionId(number(row,"inspection_id"));
        item.setJobId(number(row,"job_id"));
        item.setInspectorId(number(row,"inspector_id"));
        item.setOdometerKm((Integer)row.get("odometer_km"));
        item.setFuelLevel((String)row.get("fuel_level"));
        item.setExteriorCondition((String)row.get("exterior_condition"));
        item.setBelongings((String)row.get("belongings"));
        if(row.get("created_at") instanceof Timestamp t) item.setCreatedAt(t.toLocalDateTime());
        else if(row.get("created_at") instanceof java.time.LocalDateTime t) item.setCreatedAt(t);
        return item;
    }
    public boolean insert(VehicleInspection item) {throw new UnsupportedOperationException("Use WorkOrderService with the authenticated user");}
    public boolean update(VehicleInspection item) {throw new UnsupportedOperationException("Use WorkOrderService with the authenticated user");}
    public boolean delete(int id) {throw new UnsupportedOperationException("Audit records cannot be deleted");}
}
