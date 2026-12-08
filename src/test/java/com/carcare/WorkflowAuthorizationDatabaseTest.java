package com.carcare;

import com.carcare.dal.*;
import com.carcare.model.*;
import com.carcare.service.*;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static com.carcare.dal.JobDAO.*;
import static org.junit.jupiter.api.Assertions.*;

/** Isolated records, real SQL Server transactions, no seeded work-order updates. */
@EnabledIfEnvironmentVariable(named="CARCARE_DB_TESTS", matches="true")
class WorkflowAuthorizationDatabaseTest {
    @Test void bookingThroughReworkPaymentAndHandoverRejectsUnauthorizedCommands() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        UserDAO users = new UserDAO();
        WorkOrderService work = new WorkOrderService();
        BookingDAO bookings = new BookingDAO();
        InvoiceService billing = new InvoiceService();
        int bookingId=0, jobId=0, invoiceId=0, bay=0, vehicle=0, shift=0;
        List<Integer> createdUsers = new ArrayList<>();
        try (Connection c = DBContext.getConnection()) {
            try {
                int techRole=number(one(c,"SELECT role_id FROM roles WHERE role_name='TECHNICIAN'"),"role_id");
                String phoneBase = "09" + String.valueOf(System.nanoTime()).substring(5, 12);
                for (int n=0; n<2; n++) {
                    String name="audit_"+suffix+n;
                    assertNull(users.createUserByAdmin(name,"Test@123",name,name+"@test.invalid",phoneBase+n,techRole,"ACTIVE"));
                    createdUsers.add(users.findByUsernameOrEmail(name).getUserId());
                }
                int otherId=users.registerCustomer("audit_"+suffix+"2","Test@123","Other Customer",suffix+"@other.test",phoneBase+"2","");
                assertTrue(otherId>0);createdUsers.add(otherId);
                User tech=users.findById(createdUsers.get(0));
                User checker=users.findById(createdUsers.get(1));
                User desk=users.findByUsernameOrEmail("receptionist");
                User manager=users.findByUsernameOrEmail("manager");
                User owner=users.findByUsernameOrEmail("customer");
                int techStaff=work.actorStaffId(tech), checkerStaff=work.actorStaffId(checker);
                int customerId=number(one(c,"SELECT customer_id FROM customers WHERE user_id=?",owner.getUserId()),"customer_id");
                vehicle=insertKey(c,"INSERT INTO vehicles(customer_id,license_plate,brand,model,vehicle_type) VALUES (?,?,'Test','Test','SEDAN')",customerId,"AUD-"+suffix);
                bay=insertKey(c,"INSERT INTO service_bays(bay_name,bay_type,status) VALUES (?,'WASHING','AVAILABLE')","AUD-"+suffix);
                Map<String,Object> service=one(c,"SELECT TOP 1 service_id,estimated_duration_minutes,base_price FROM services WHERE status='ACTIVE' AND bay_type='WASHING' ORDER BY service_id");
                int serviceId=number(service,"service_id");
                execute(c,"INSERT INTO technician_skills(staff_id,service_id,proficiency_level) VALUES (?,?,'EXPERT')",techStaff,serviceId);
                LocalDateTime time=LocalDateTime.now().plusDays(20).withHour(9).withMinute(0).withSecond(0).withNano(0);
                shift=insertKey(c,"INSERT INTO work_shifts(staff_id,shift_date,start_time,end_time,status) VALUES (?,?,'08:00','17:00','SCHEDULED')",techStaff,time.toLocalDate());
                Booking booking=new Booking(); booking.setCustomerId(customerId); booking.setVehicleId(vehicle); booking.setBookingTime(time);
                BookingService line=new BookingService();line.setServiceId(serviceId);booking.setServices(List.of(line));
                assertNull(new BookingServiceManager().createBookingWithError(booking));
                bookingId=booking.getBookingId(); final int bid=bookingId;
                assertFalse(bookings.transitionStatus(bid,"confirm",owner.getUserId(),"Spoofed confirmation"));
                assertEquals("PENDING",one(c,"SELECT status FROM bookings WHERE booking_id=?",bid).get("status"));
                assertTrue(bookings.transitionStatus(bid,"confirm",desk.getUserId(),"Confirmed"));
                assertFalse(bookings.transitionStatus(bid,"confirm",desk.getUserId(),"Replay"));
                assertNotNull(new DispatchDAO().assignOrReassignStage(bid,null,bay,techStaff,time,time.plusMinutes(number(service,"estimated_duration_minutes")),"WASHING",List.of(serviceId),owner.getUserId()));
                assertNull(new DispatchDAO().assignOrReassignStage(bid,null,bay,techStaff,time,time.plusMinutes(number(service,"estimated_duration_minutes")),"WASHING",List.of(serviceId),desk.getUserId()));
                final int assignedShift=shift, assignedBay=bay;
                Map<String,String> shifted=Map.of("action","shift","id",""+assignedShift,"staffId",""+techStaff,"date",time.toLocalDate().toString(),"start","09:15","end","17:00","status","SCHEDULED");
                assertThrows(IllegalArgumentException.class,()->new OperationsDAO().save(shifted,true,manager,null));
                assertEquals("08:00",String.valueOf(one(c,"SELECT start_time FROM work_shifts WHERE shift_id=?",assignedShift).get("start_time")).substring(0,5));
                Map<String,String> changedBay=Map.of("action","bay","id",""+assignedBay,"bay_name","AUD-"+suffix,"bay_type","DETAILING","status","AVAILABLE");
                assertThrows(IllegalArgumentException.class,()->new CatalogDAO().save(changedBay,false,manager.getUserId(),manager,null));
                assertEquals("WASHING",one(c,"SELECT bay_type FROM service_bays WHERE bay_id=?",assignedBay).get("bay_type"));
                assertThrows(IllegalArgumentException.class,()->work.checkIn(bid,checkerStaff,100,"HALF","OK","",List.of(),desk));
                assertTrue(rows(c,"SELECT job_id FROM job_cards WHERE booking_id=?",bid).isEmpty());
                jobId=work.checkIn(bid,work.actorStaffId(desk),100,"HALF","OK","",List.of(),desk); final int jid=jobId;
                assertThrows(IllegalArgumentException.class,()->work.start(jid,checker));
                assertThrows(IllegalArgumentException.class,()->work.submitQC(jid,tech));
                work.start(jid,tech);
                int item=number(work.items(jid,tech).get(0),"job_service_id");
                assertThrows(IllegalArgumentException.class,()->work.completeItem(jid,item,"Wrong technician",checker));
                int wrongTypeService=number(one(c,"SELECT TOP 1 service_id FROM services WHERE bay_type='DETAILING' AND status='ACTIVE'"),"service_id");
                int unassignedItem=insertKey(c,"INSERT INTO job_card_services(job_id,service_id,final_price,status) VALUES (?,?,1,'PENDING')",jid,wrongTypeService);
                assertThrows(IllegalArgumentException.class,()->work.completeItem(jid,unassignedItem,"No matching stage",tech));
                assertEquals("PENDING",one(c,"SELECT status FROM job_card_services WHERE job_service_id=?",unassignedItem).get("status"));
                execute(c,"DELETE FROM job_card_services WHERE job_service_id=?",unassignedItem);
                work.propose(jid,serviceId,"Extra cleaning",new BigDecimal("100.00"),tech);
                int request=number(one(c,"SELECT request_id FROM additional_service_requests WHERE job_id=?",jid),"request_id");
                assertThrows(IllegalArgumentException.class,()->work.approve(request,true,tech));
                assertThrows(IllegalArgumentException.class,()->work.approve(request,true,desk));
                User otherCustomer=users.findById(otherId);
                assertThrows(IllegalArgumentException.class,()->work.approve(request,true,otherCustomer));
                work.approve(request,true,owner);
                assertThrows(IllegalArgumentException.class,()->work.approve(request,true,owner));
                for(Map<String,Object> it:work.items(jid,tech)) work.completeItem(jid,number(it,"job_service_id"),"Completed",tech);
                work.submitQC(jid,tech);
                Set<Integer> ids=new HashSet<>();for(Map<String,Object> it:work.items(jid,tech)) ids.add(number(it,"job_service_id"));
                int past=insertKey(c,"INSERT INTO assignments(booking_id,bay_id,technician_id,start_time,estimated_end_time,status) VALUES (?,?,?,?,?,'REASSIGNED')",bid,bay,checkerStaff,time,time.plusMinutes(30));
                assertFalse((boolean)work.detail(jid,checker).get("can_qc"));
                assertThrows(IllegalArgumentException.class,()->work.qc(jid,checkerStaff,ids,ids,"Former assignee",checker));
                execute(c,"DELETE FROM assignments WHERE assignment_id=?",past);
                assertFalse((boolean)work.detail(jid,tech).get("can_qc"));
                assertTrue((boolean)work.detail(jid,checker).get("can_qc"));
                assertFalse((boolean)work.detail(jid,checker).get("can_work"));
                assertThrows(IllegalArgumentException.class,()->work.qc(jid,checkerStaff,ids,ids,"Spoofed",manager));
                assertThrows(IllegalArgumentException.class,()->work.qc(jid,techStaff,ids,ids,"Self",tech));
                assertThrows(IllegalArgumentException.class,()->work.qc(jid,checkerStaff,ids,Set.of(),"Missing checklist",checker));
                assertThrows(IllegalArgumentException.class,()->work.addPhotos(jid,List.of("rejected.jpg"),"AFTER","",checker));
                assertEquals("QC_PENDING",one(c,"SELECT status FROM job_cards WHERE job_id=?",jid).get("status"));
                assertTrue(rows(c,"SELECT qc_id FROM quality_checks WHERE job_id=?",jid).isEmpty());
                String trigger="audit_qc_"+suffix;
                try {
                    execute(c,"CREATE TRIGGER "+trigger+" ON quality_checks AFTER INSERT AS BEGIN IF EXISTS(SELECT 1 FROM inserted WHERE job_id="+jid+") THROW 51000, 'Injected QC storage failure', 1; END");
                    assertThrows(java.sql.SQLException.class,()->work.qc(jid,checkerStaff,Set.of(),ids,"Rollback this rework",checker));
                    assertTrue(rows(c,"SELECT job_service_id FROM job_card_services WHERE job_id=? AND status<>'COMPLETED'",jid).isEmpty());
                    assertEquals("QC_PENDING",one(c,"SELECT status FROM job_cards WHERE job_id=?",jid).get("status"));
                    assertTrue(rows(c,"SELECT qc_id FROM quality_checks WHERE job_id=?",jid).isEmpty());
                } finally { execute(c,"DROP TRIGGER IF EXISTS "+trigger); }
                work.qc(jid,checkerStaff,Set.of(),ids,"Needs rework",checker);
                assertEquals("IN_SERVICE",one(c,"SELECT status FROM job_cards WHERE job_id=?",jid).get("status"));
                assertFalse((boolean)work.detail(jid,checker).get("can_work"));
                assertFalse((boolean)work.detail(jid,checker).get("can_qc"));
                assertEquals(1,work.quality(jid,checker).size());
                assertFalse(billing.createInvoiceForBooking(bid,InvoiceService.DEFAULT_VAT_RATE,desk.getUserId()).isSuccess());
                assertThrows(IllegalArgumentException.class,()->work.submitQC(jid,tech));
                work.start(jid,tech);
                for(int id:ids) work.completeItem(jid,id,"Reworked",tech);
                work.submitQC(jid,tech);
                work.qc(jid,checkerStaff,ids,ids,"Passed",checker);
                assertEquals("QC_PASSED",work.detail(jid,checker).get("status"));
                assertFalse((boolean)work.detail(jid,checker).get("can_work"));
                assertFalse((boolean)work.detail(jid,checker).get("can_qc"));
                assertTrue(work.jobsByRoute(checker,"/quality-checks","ALL").stream().anyMatch(row->number(row,"job_id")==jid));
                assertThrows(IllegalArgumentException.class,()->work.qc(jid,checkerStaff,ids,ids,"Replay",checker));
                assertEquals(2,rows(c,"SELECT qc_id FROM quality_checks WHERE job_id=?",jid).size());
                assertFalse(billing.createInvoiceForBooking(bid,InvoiceService.DEFAULT_VAT_RATE,owner.getUserId()).isSuccess());
                InvoiceService.ServiceResult generated=billing.createInvoiceForBooking(bid,InvoiceService.DEFAULT_VAT_RATE,desk.getUserId());
                assertTrue(generated.isSuccess(),generated.getMessage()); invoiceId=generated.getInvoice().getInvoiceId();
                final int inv=invoiceId;BigDecimal total=generated.getInvoice().getTotalAmount();
                assertFalse(billing.recordPayment(inv,"CASH",BigDecimal.ONE,"DENIED-"+suffix,owner.getUserId()).isSuccess());
                assertTrue(rows(c,"SELECT payment_id FROM payments WHERE invoice_id=?",inv).isEmpty());
                assertTrue(billing.recordPayment(inv,"CASH",BigDecimal.ONE,"PART-"+suffix,desk.getUserId()).isSuccess());
                assertFalse(billing.recordPayment(inv,"CASH",BigDecimal.ONE,"PART-"+suffix,desk.getUserId()).isSuccess());
                assertFalse(billing.confirmVehicleHandover(inv,desk.getUserId(),"Partial").isSuccess());
                assertEquals("IN_PROGRESS",one(c,"SELECT status FROM bookings WHERE booking_id=?",bid).get("status"));
                assertTrue(billing.recordPayment(inv,"BANK_TRANSFER",total.subtract(BigDecimal.ONE),"FINAL-"+suffix,desk.getUserId()).isSuccess());
                assertFalse(billing.confirmVehicleHandover(inv,owner.getUserId(),"Wrong actor").isSuccess());
                assertTrue(billing.confirmVehicleHandover(inv,desk.getUserId(),"Delivered").isSuccess());
                assertFalse(billing.confirmVehicleHandover(inv,desk.getUserId(),"Replay").isSuccess());
                assertEquals("DONE",one(c,"SELECT status FROM job_cards WHERE job_id=?",jid).get("status"));
                assertEquals(desk.getUserId(),number(one(c,"SELECT changed_by FROM booking_history WHERE booking_id=? AND new_status='COMPLETED'",bid),"changed_by"));
                assertEquals(2,rows(c,"SELECT audit_id FROM audit_logs WHERE entity_type='INVOICE' AND entity_id=? AND action_name='PAYMENT_RECEIVED' AND actor_user_id=?",String.valueOf(inv),desk.getUserId()).size());
                Review review=new Review();review.setBookingId(bid);review.setRating(5);review.setComment("Good");
                assertFalse(new ReviewDAO().insertForUser(review,checker.getUserId()));
                assertTrue(new ReviewDAO().insertForUser(review,owner.getUserId()));
                assertFalse(new ReviewDAO().insertForUser(review,owner.getUserId()));
            } finally {
                if(bookingId>0) {
                    execute(c,"DELETE FROM audit_logs WHERE (entity_type='JOB_CARD' AND entity_id=?) OR (entity_type='INVOICE' AND entity_id=?) OR (entity_type='REVIEW' AND entity_id IN (SELECT CONVERT(varchar(64),review_id) FROM reviews WHERE booking_id=?))",String.valueOf(jobId),String.valueOf(invoiceId),bookingId);
                    execute(c,"DELETE FROM reviews WHERE booking_id=?",bookingId);
                    execute(c,"DELETE FROM payments WHERE invoice_id=?",invoiceId);
                    execute(c,"DELETE FROM invoice_items WHERE invoice_id=?",invoiceId);
                    execute(c,"DELETE FROM invoices WHERE booking_id=?",bookingId);
                    execute(c,"DELETE FROM quality_checks WHERE job_id=?",jobId);
                    execute(c,"DELETE FROM job_card_services WHERE job_id=?",jobId);
                    execute(c,"DELETE FROM additional_service_requests WHERE job_id=?",jobId);
                    execute(c,"DELETE FROM vehicle_inspections WHERE job_id=?",jobId);
                    execute(c,"DELETE FROM job_cards WHERE job_id=?",jobId);
                    execute(c,"DELETE FROM assignments WHERE booking_id=?",bookingId);
                    execute(c,"DELETE FROM booking_services WHERE booking_id=?",bookingId);
                    execute(c,"DELETE FROM booking_history WHERE booking_id=?",bookingId);
                    execute(c,"DELETE FROM bookings WHERE booking_id=?",bookingId);
                }
                if(vehicle>0)execute(c,"DELETE FROM vehicles WHERE vehicle_id=?",vehicle);
                if(bay>0)execute(c,"DELETE FROM service_bays WHERE bay_id=?",bay);
                if(shift>0)execute(c,"DELETE FROM work_shifts WHERE shift_id=?",shift);
                for(int uid:createdUsers) {
                    execute(c,"DELETE FROM customers WHERE user_id=?",uid);
                    execute(c,"DELETE FROM technician_skills WHERE staff_id IN (SELECT staff_id FROM staff WHERE user_id=?)",uid);
                    execute(c,"DELETE FROM staff WHERE user_id=?",uid);execute(c,"DELETE FROM employees WHERE user_id=?",uid);execute(c,"DELETE FROM users WHERE user_id=?",uid);
                }
            }
        }
    }
}
