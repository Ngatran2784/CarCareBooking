package com.carcare;

import com.carcare.dal.*;
import com.carcare.model.User;
import com.carcare.service.WorkOrderService;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static com.carcare.dal.JobDAO.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="CARCARE_DB_TESTS", matches="true")
class QcHistoryDatabaseTest {
    @Test void oneWorkerAcrossStages() throws Exception { stages("SAME"); }
    @Test void sequentialWorkers() throws Exception { stages("SEQUENTIAL"); }
    @Test void replacedWorkerCannotQcAndHistoryRemainsVisible() throws Exception { stages("REASSIGNED"); }

    private void stages(String scenario) throws Exception {
        String tag=UUID.randomUUID().toString().substring(0,8);
        int booking=0,job=0;
        List<Integer> userIds=new ArrayList<>(),bays=new ArrayList<>();
        UserDAO users=new UserDAO(); WorkOrderService work=new WorkOrderService();
        try(Connection c=DBContext.getConnection()) {
            try {
                int role=number(one(c,"SELECT role_id FROM roles WHERE role_name='TECHNICIAN'"),"role_id");
                for(int n=0;n<2;n++) {
                    String name="qcstage_"+tag+n;
                    assertNull(users.createUserByAdmin(name,"Test@123",name,name+"@test.invalid","09"+String.valueOf(System.nanoTime()).substring(5,12)+n,role,"ACTIVE"));
                    userIds.add(users.findByUsernameOrEmail(name).getUserId());
                }
                User first=users.findById(userIds.get(0)),second=users.findById(userIds.get(1)),checker=users.findById(4),desk=users.findById(3);
                int firstStaff=work.actorStaffId(first),secondStaff=work.actorStaffId(second),checkerStaff=work.actorStaffId(checker);
                Map<String,Object> wash=one(c,"SELECT TOP 1 service_id,estimated_duration_minutes FROM services WHERE status='ACTIVE' AND bay_type='WASHING' ORDER BY service_id");
                Map<String,Object> detail=one(c,"SELECT TOP 1 service_id,estimated_duration_minutes FROM services WHERE status='ACTIVE' AND bay_type='DETAILING' ORDER BY service_id");
                int washService=number(wash,"service_id"),detailService=number(detail,"service_id");
                for(String type:List.of("WASHING","DETAILING")) bays.add(insertKey(c,"INSERT INTO service_bays(bay_name,bay_type,status) VALUES (?,?,'AVAILABLE')",tag+type,type));
                LocalDateTime start=LocalDateTime.now().plusDays(22).withHour(9).withMinute(0).withSecond(0).withNano(0);
                LocalDateTime middle=start.plusMinutes(number(wash,"estimated_duration_minutes")),end=middle.plusMinutes(number(detail,"estimated_duration_minutes"));
                for(int staff:List.of(firstStaff,secondStaff)) {
                    execute(c,"INSERT INTO work_shifts(staff_id,shift_date,start_time,end_time,status) VALUES (?,?,'08:00','18:00','SCHEDULED')",staff,start.toLocalDate());
                    for(int service:List.of(washService,detailService)) execute(c,"INSERT INTO technician_skills(staff_id,service_id,proficiency_level) VALUES (?,?,'EXPERT')",staff,service);
                }
                Map<String,Object> vehicle=one(c,"SELECT TOP 1 vehicle_id,customer_id FROM vehicles ORDER BY vehicle_id");
                String code="STAGES-"+tag;
                booking=insertKey(c,"INSERT INTO bookings(booking_code,customer_id,vehicle_id,booking_time,status) VALUES (?,?,?,?,'CONFIRMED')",code,vehicle.get("customer_id"),vehicle.get("vehicle_id"),start);
                for(int service:List.of(washService,detailService)) execute(c,"INSERT INTO booking_services(booking_id,service_id,price) VALUES (?,?,100)",booking,service);
                int firstAssignment=insertKey(c,"INSERT INTO assignments(booking_id,bay_id,technician_id,start_time,estimated_end_time,status) VALUES (?,?,?,?,?,'ASSIGNED')",booking,bays.get(0),firstStaff,start,middle);
                User detailWorker="SAME".equals(scenario)?first:second;
                execute(c,"INSERT INTO assignments(booking_id,bay_id,technician_id,start_time,estimated_end_time,status) VALUES (?,?,?,?,?,'ASSIGNED')",booking,bays.get(1),work.actorStaffId(detailWorker),middle,end);
                job=work.checkIn(booking,work.actorStaffId(desk),10,"HALF","OK","",List.of(),desk);final int jid=job;
                int washItem=number(one(c,"SELECT job_service_id FROM job_card_services WHERE job_id=? AND service_id=?",job,washService),"job_service_id");
                int detailItem=number(one(c,"SELECT job_service_id FROM job_card_services WHERE job_id=? AND service_id=?",job,detailService),"job_service_id");
                work.start(job,first);
                User washWorker=first;
                if("REASSIGNED".equals(scenario)) {
                    assertNull(new DispatchDAO().assignOrReassignStage(booking,firstAssignment,bays.get(0),secondStaff,start,middle,"WASHING",List.of(washService),2));
                    assertEquals("REASSIGNED",one(c,"SELECT status FROM assignments WHERE assignment_id=?",firstAssignment).get("status"));
                    assertThrows(IllegalArgumentException.class,()->work.completeItem(jid,washItem,"Old worker",first));
                    washWorker=second;work.start(job,second);
                }
                work.completeItem(job,washItem,"Washed",washWorker);
                if(!"SAME".equals(scenario)) assertThrows(IllegalArgumentException.class,()->work.completeItem(jid,detailItem,"Wrong stage",first));
                work.start(job,detailWorker);work.completeItem(job,detailItem,"Detailed",detailWorker);work.submitQC(job,detailWorker);
                final int bid=booking;
                assertTrue(new DispatchDAO().getDispatchableBookings(null).stream().noneMatch(row->number(row,"bookingId")==bid));
                assertTrue(new DispatchDAO().getAssignmentsForDate(start.toLocalDate()).stream().anyMatch(row->number(row,"bookingId")==bid));
                Set<Integer> all=Set.of(washItem,detailItem);
                if("REASSIGNED".equals(scenario)) {
                    // Even without the replaced assignment, the recorded WORK_STARTED actor prevents self-QC.
                    execute(c,"DELETE FROM assignments WHERE assignment_id=?",firstAssignment);
                }
                for(User worker:List.of(first,second)) {
                    if("SAME".equals(scenario) && worker.getUserId()==second.getUserId()) continue;
                    int staff=work.actorStaffId(worker);
                    assertFalse((boolean)work.detail(job,worker).get("can_qc"));
                    assertThrows(IllegalArgumentException.class,()->work.qc(jid,staff,all,all,"Self QC",worker));
                }
                assertTrue(rows(c,"SELECT qc_id FROM quality_checks WHERE job_id=?",job).isEmpty());
                work.qc(job,checkerStaff,Set.of(washItem),all,"Detail needs rework",checker);
                assertHistory(work,checker,job,code,"REWORK_REQUIRED");
                assertFalse((boolean)work.detail(job,checker).get("can_work"));
                assertThrows(IllegalArgumentException.class,()->work.completeItem(jid,detailItem,"Checker cannot repair",checker));
                work.start(job,detailWorker);work.completeItem(job,detailItem,"Repaired",detailWorker);work.submitQC(job,detailWorker);
                work.qc(job,checkerStaff,all,all,"Passed",checker);
                assertHistory(work,checker,job,code,"PASSED");
                assertEquals(0,work.jobPage(checker,"/quality-checks","REWORK_REQUIRED",code,1).total());
                assertThrows(IllegalArgumentException.class,()->work.qc(jid,checkerStaff,all,all,"Replay",checker));
                assertEquals(2,rows(c,"SELECT qc_id FROM quality_checks WHERE job_id=?",job).size());
                execute(c,"UPDATE job_cards SET status='DONE' WHERE job_id=?",job);
                assertHistory(work,checker,job,code,"PASSED");
                assertEquals(1,work.jobPage(checker,"/quality-checks","DONE",code,1).total());
            } finally {
                cleanJob(c,booking,job);
                for(int uid:userIds) {
                    execute(c,"DELETE FROM work_shifts WHERE staff_id IN (SELECT staff_id FROM staff WHERE user_id=?)",uid);
                    execute(c,"DELETE FROM technician_skills WHERE staff_id IN (SELECT staff_id FROM staff WHERE user_id=?)",uid);
                    execute(c,"DELETE FROM staff WHERE user_id=?",uid);execute(c,"DELETE FROM employees WHERE user_id=?",uid);execute(c,"DELETE FROM users WHERE user_id=?",uid);
                }
                for(int bay:bays) execute(c,"DELETE FROM service_bays WHERE bay_id=?",bay);
            }
        }
    }

    private void assertHistory(WorkOrderService work,User checker,int job,String code,String result) throws Exception {
        assertEquals(1,work.jobPage(checker,"/quality-checks",result,code,1).total());
        assertEquals(job,number(work.jobPage(checker,"/jobs","ALL","JOB-"+job,1).jobs().get(0),"job_id"));
        assertFalse((boolean)work.detail(job,checker).get("can_work"));
        assertFalse((boolean)work.detail(job,checker).get("can_qc"));
        assertFalse(work.quality(job,checker).isEmpty());
    }

    @Test void historyBeyondTwoHundredRowsIsPagedAndSearchableWithoutLeakingOtherJobs() throws Exception {
        String prefix="QCPAGE-"+UUID.randomUUID().toString().substring(0,8);
        WorkOrderService work=new WorkOrderService();UserDAO users=new UserDAO();
        User checker=users.findById(4),outsider=users.findById(22);
        try(Connection c=DBContext.getConnection()) {
            try {
                execute(c,"DECLARE @i int=1,@b int,@j int; WHILE @i<=205 BEGIN "
                        + "INSERT INTO bookings(booking_code,customer_id,vehicle_id,booking_time,status) VALUES (CONCAT(?,@i),1,1,CURRENT_TIMESTAMP,'IN_PROGRESS'); SET @b=SCOPE_IDENTITY(); "
                        + "INSERT INTO job_cards(booking_id,status) VALUES (@b,CASE WHEN @i%2=0 THEN 'IN_SERVICE' ELSE 'DONE' END); SET @j=SCOPE_IDENTITY(); "
                        + "INSERT INTO quality_checks(job_id,checker_id,status,notes) VALUES (@j,11,CASE WHEN @i%2=0 THEN 'REWORK_REQUIRED' ELSE 'PASSED' END,'Page fixture'); SET @i=@i+1; END",prefix);
                JobDAO.JobPage first=work.jobPage(checker,"/quality-checks","ALL",prefix,1);
                assertEquals(205,first.total());assertEquals(21,first.pageCount());assertEquals(10,first.jobs().size());
                JobDAO.JobPage last=work.jobPage(checker,"/quality-checks","ALL",prefix,999);
                assertEquals(21,last.page());assertEquals(5,last.jobs().size());
                int oldest=number(one(c,"SELECT MIN(j.job_id) job_id FROM job_cards j JOIN bookings b ON b.booking_id=j.booking_id WHERE b.booking_code LIKE ?",prefix+"%"),"job_id");
                assertTrue(last.jobs().stream().anyMatch(j->number(j,"job_id")==oldest));
                assertEquals(1,work.jobPage(checker,"/quality-checks","PASSED","JOB-"+oldest,1).total());
                assertEquals(103,work.jobPage(checker,"/quality-checks","PASSED",prefix,1).total());
                assertEquals(102,work.jobPage(checker,"/quality-checks","REWORK_REQUIRED",prefix,1).total());
                assertEquals(0,work.jobPage(outsider,"/quality-checks","ALL",prefix,1).total());
                assertThrows(IllegalArgumentException.class,()->work.detail(oldest,outsider));
                assertEquals("DONE",work.detail(oldest,checker).get("status"));
            } finally {
                execute(c,"DELETE FROM quality_checks WHERE job_id IN (SELECT j.job_id FROM job_cards j JOIN bookings b ON b.booking_id=j.booking_id WHERE b.booking_code LIKE ?)",prefix+"%");
                execute(c,"DELETE FROM job_cards WHERE booking_id IN (SELECT booking_id FROM bookings WHERE booking_code LIKE ?)",prefix+"%");
                execute(c,"DELETE FROM bookings WHERE booking_code LIKE ?",prefix+"%");
            }
        }
    }

    private void cleanJob(Connection c,int booking,int job) throws Exception {
        if(job>0) {
            execute(c,"DELETE FROM audit_logs WHERE entity_type='JOB_CARD' AND entity_id=?",String.valueOf(job));
            execute(c,"DELETE FROM quality_checks WHERE job_id=?",job);execute(c,"DELETE FROM job_card_services WHERE job_id=?",job);
            execute(c,"DELETE FROM vehicle_inspections WHERE job_id=?",job);execute(c,"DELETE FROM job_cards WHERE job_id=?",job);
        }
        if(booking>0) {
            execute(c,"DELETE FROM booking_history WHERE booking_id=?",booking);execute(c,"DELETE FROM assignments WHERE booking_id=?",booking);
            execute(c,"DELETE FROM booking_services WHERE booking_id=?",booking);execute(c,"DELETE FROM bookings WHERE booking_id=?",booking);
        }
    }
}
