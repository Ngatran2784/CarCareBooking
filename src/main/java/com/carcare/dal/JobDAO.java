package com.carcare.dal;

import com.carcare.model.JobCard;
import java.sql.*;
import java.util.*;

/** JDBC access shared by the work-order transaction boundary. */
public class JobDAO extends DBContext {
    public static List<Map<String,Object>> rows(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement p = prepare(c, sql, args); ResultSet r = p.executeQuery()) {
            List<Map<String,Object>> result = new ArrayList<>();
            while (r.next()) {
                Map<String,Object> row = new LinkedHashMap<>();
                for (int i=1;i<=r.getMetaData().getColumnCount();i++) {
                    String label=r.getMetaData().getColumnLabel(i); Object value=r.getObject(i);
                    row.put(label,value);
                    if(value instanceof java.time.LocalDateTime dt) row.put(label+"_display",com.carcare.util.FormatUtil.formatDateTime(dt));
                    else if(value instanceof Timestamp ts) row.put(label+"_display",com.carcare.util.FormatUtil.formatDateTime(ts.toLocalDateTime()));
                }
                result.add(row);
            }
            return result;
        }
    }
    public static Map<String,Object> one(Connection c, String sql, Object... args) throws SQLException {
        List<Map<String,Object>> list = rows(c,sql,args);
        if (list.isEmpty()) throw new IllegalArgumentException("Không tìm thấy dữ liệu phù hợp.");
        return list.get(0);
    }
    public static int execute(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement p=prepare(c,sql,args)) { return p.executeUpdate(); }
    }
    public static int insertKey(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement p=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)) {
            bind(p,args); p.executeUpdate();
            try (ResultSet r=p.getGeneratedKeys()) { if (r.next()) return r.getInt(1); }
            throw new SQLException("Missing generated key");
        }
    }
    private static PreparedStatement prepare(Connection c,String sql,Object[] args) throws SQLException {
        PreparedStatement p=c.prepareStatement(sql);
        try { bind(p,args); return p; } catch(SQLException e) { p.close(); throw e; }
    }
    private static void bind(PreparedStatement p,Object[] args) throws SQLException {
        for(int i=0;i<args.length;i++) p.setObject(i+1,args[i]);
    }
    public static int number(Map<String,Object> row,String key) { return ((Number)row.get(key)).intValue(); }
    public JobCard findById(int id) {
        try(Connection c=getConnection()) { return map(one(c,"SELECT * FROM job_cards WHERE job_id=?",id)); }
        catch(SQLException e) { throw new IllegalStateException("Không thể đọc thẻ công việc",e); }
        catch(IllegalArgumentException e) { return null; }
    }
    public List<JobCard> findAll() {
        try(Connection c=getConnection()) {
            List<JobCard> result=new ArrayList<>();
            for(Map<String,Object> row:rows(c,"SELECT * FROM job_cards ORDER BY job_id DESC")) result.add(map(row));
            return result;
        } catch(SQLException e) { throw new IllegalStateException("Không thể đọc thẻ công việc",e); }
    }
    private JobCard map(Map<String,Object> row) {
        JobCard j=new JobCard(); j.setJobId(number(row,"job_id")); j.setBookingId(number(row,"booking_id"));
        j.setAssignmentId((Integer)row.get("assignment_id")); j.setStatus((String)row.get("status")); j.setNotes((String)row.get("notes"));
        if(row.get("start_time") instanceof Timestamp t) j.setStartTime(t.toLocalDateTime());
        if(row.get("completed_time") instanceof Timestamp t) j.setCompletedTime(t.toLocalDateTime());
        return j;
    }
    // Creation and state changes must go through WorkOrderService to preserve invariants.
    public boolean insert(JobCard item) { throw new UnsupportedOperationException("Use check-in workflow"); }
    public boolean update(JobCard item) { throw new UnsupportedOperationException("Use work-order actions"); }
    public boolean delete(int id) { throw new UnsupportedOperationException("Work orders are audit records"); }
}