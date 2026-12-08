package com.carcare;

import com.carcare.dal.DBContext;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.*;
import java.util.regex.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static com.carcare.dal.JobDAO.*;
import static org.junit.jupiter.api.Assertions.*;

/** Run against a separate Tomcat bound to the SAME disposable database as DB_URL. */
@EnabledIfEnvironmentVariable(named="CARCARE_HTTP_BASE", matches="http://(localhost|127\\.0\\.0\\.1):[0-9]+/carcare")
class WorkflowHttpTest {
    private final String base=System.getenv("CARCARE_HTTP_BASE");
    private static class Session {
        final HttpClient client=HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).build();
        final String base;
        Session(String base,String username,String password) throws Exception {
            this.base=base;
            HttpResponse<String> login=get("/auth?action=login");
            assertEquals(200,login.statusCode());
            Matcher token=Pattern.compile("name=\"csrfToken\"\\s+value=\"([^\"]+)\"").matcher(login.body());
            assertTrue(token.find());
            assertEquals(302,post("/auth",Map.of("username",username,"password",password,"csrfToken",token.group(1))).statusCode(), username);
            assertEquals(200,get("/home").statusCode(),username);
        }
        HttpResponse<String> get(String path) throws Exception {
            return client.send(HttpRequest.newBuilder(URI.create(base+path)).GET().build(),HttpResponse.BodyHandlers.ofString());
        }
        HttpResponse<String> post(String path,Map<String,String> values) throws Exception {
            StringJoiner encoded=new StringJoiner("&");
            values.forEach((k,v)->encoded.add(URLEncoder.encode(k,StandardCharsets.UTF_8)+"="+URLEncoder.encode(v,StandardCharsets.UTF_8)));
            return client.send(HttpRequest.newBuilder(URI.create(base+path)).header("Content-Type","application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(encoded.toString())).build(),HttpResponse.BodyHandlers.ofString());
        }
        String csrf() throws Exception {
            Matcher matcher=Pattern.compile("name=\"csrfToken\"\\s+value=\"([^\"]+)\"").matcher(get("/users?action=profile").body());
            assertTrue(matcher.find(),"CSRF token must render");return matcher.group(1);
        }
    }

    @Test void independentTechnicianCanFollowSuccessfulQcRedirectWithoutWorkAssignment() throws Exception {
        int booking=0,job=0,workerId=0,bay=0;
        boolean addedCustomerRole=false;
        String suffix=UUID.randomUUID().toString().substring(0,8);
        try(Connection c=DBContext.getConnection()) {
            try {
                com.carcare.dal.UserDAO users=new com.carcare.dal.UserDAO();
                com.carcare.service.WorkOrderService work=new com.carcare.service.WorkOrderService();
                String workerName="qc_worker_"+suffix;
                int role=number(one(c,"SELECT role_id FROM roles WHERE role_name='TECHNICIAN'"),"role_id");
                assertNull(users.createUserByAdmin(workerName,"Test@123","QC worker",workerName+"@test.invalid",
                        "09"+String.valueOf(System.nanoTime()).substring(5,13),role,"ACTIVE"));
                workerId=users.findByUsernameOrEmail(workerName).getUserId();
                int workerStaff=work.actorStaffId(users.findById(workerId));
                int checkerStaff=work.actorStaffId(users.findById(4));
                bay=insertKey(c,"INSERT INTO service_bays(bay_name,bay_type,status) VALUES (?,'WASHING','AVAILABLE')","QC-"+suffix);
                Map<String,Object> vehicle=one(c,"SELECT TOP 1 vehicle_id,customer_id FROM vehicles ORDER BY vehicle_id");
                int service=number(one(c,"SELECT TOP 1 service_id FROM services WHERE status='ACTIVE' AND bay_type='WASHING' ORDER BY service_id"),"service_id");
                String code="QCREDIR-"+suffix;
                booking=insertKey(c,"INSERT INTO bookings(booking_code,customer_id,vehicle_id,booking_time,status) VALUES (?,?,?,CURRENT_TIMESTAMP,'CONFIRMED')",code,vehicle.get("customer_id"),vehicle.get("vehicle_id"));
                execute(c,"INSERT INTO booking_services(booking_id,service_id,price) VALUES (?,?,100)",booking,service);
                execute(c,"INSERT INTO assignments(booking_id,bay_id,technician_id,start_time,estimated_end_time,status) VALUES (?,?,?,CURRENT_TIMESTAMP,DATEADD(minute,30,CURRENT_TIMESTAMP),'ASSIGNED')",booking,bay,workerStaff);
                job=work.checkIn(booking,work.actorStaffId(users.findById(3)),100,"HALF","OK","",List.of(),users.findById(3));
                int item=number(one(c,"SELECT job_service_id FROM job_card_services WHERE job_id=?",job),"job_service_id");
                Session worker=new Session(base,workerName,"Test@123");
                Session checker=new Session(base,"technician","Tech@123");
                addedCustomerRole=execute(c,"INSERT INTO user_roles(user_id,role_id) SELECT 4,role_id FROM roles WHERE role_name='CUSTOMER' "
                        + "AND NOT EXISTS (SELECT 1 FROM user_roles ur JOIN roles r ON r.role_id=ur.role_id WHERE ur.user_id=4 AND r.role_name='CUSTOMER')")>0;
                // Verify the HTTP server sees this randomly named fixture before issuing writes.
                assertTrue(worker.get("/jobs?jobId="+job).body().contains(code));
                String workerToken=worker.csrf();
                for(String action:List.of("start","completeItem","submitQC")) {
                    assertEquals(302,worker.post("/jobs",Map.of("action",action,"jobId",""+job,"itemId",""+item,"result","Completed by assigned technician","csrfToken",workerToken)).statusCode(),action);
                }
                assertEquals("QC_PENDING",one(c,"SELECT status FROM job_cards WHERE job_id=?",job).get("status"));
                assertFalse(worker.get("/jobs?jobId="+job).body().contains("Lưu kết quả QC"));
                Map<String,String> review=new HashMap<>(Map.of("action","review","jobId",""+job,"reviewed",""+item,"passed",""+item,"checkerId",""+checkerStaff,"csrfToken",workerToken));
                assertEquals(400,worker.post("/quality-checks",review).statusCode());
                assertTrue(rows(c,"SELECT qc_id FROM quality_checks WHERE job_id=?",job).isEmpty());
                assertEquals("QC_PENDING",one(c,"SELECT status FROM job_cards WHERE job_id=?",job).get("status"));
                String before=checker.get("/jobs?jobId="+job).body();
                assertTrue(before.contains("Lưu kết quả QC"));
                assertFalse(before.contains("name=\"checkerId\""));
                review.put("csrfToken",checker.csrf());review.put("checkerId",""+workerStaff);
                int resultCount=0;
                for (String outcome : List.of("REWORK_REQUIRED", "PASSED")) {
                    if ("REWORK_REQUIRED".equals(outcome)) {review.remove("passed");review.put("notes","Repair the item");}
                    else review.put("passed",""+item);
                    HttpResponse<String> saved=checker.post("/quality-checks",review);
                    assertEquals(302,saved.statusCode());
                    String location=saved.headers().firstValue("Location").orElseThrow();
                    assertTrue(location.startsWith("/carcare/quality-checks?jobId="+job+"&"),location);
                    assertEquals("PASSED".equals(outcome)?"QC_PASSED":"IN_SERVICE",one(c,"SELECT status FROM job_cards WHERE job_id=?",job).get("status"));
                    assertEquals(checkerStaff,number(one(c,"SELECT TOP 1 checker_id FROM quality_checks WHERE job_id=? ORDER BY qc_id DESC",job),"checker_id"));
                    HttpResponse<String> after=checker.get(location.substring("/carcare".length()));
                    assertEquals(200,after.statusCode(),"Checker must retain read access after "+outcome);
                    assertTrue(after.body().contains("Đã lưu kết quả QC thành công."));
                    assertTrue(after.body().contains("Danh sách QC"));
                    assertFalse(after.body().contains("Bạn không được phân công công việc này"));
                    assertFalse(after.body().contains("Lưu kết quả QC"));
                    assertFalse(checker.get("/quality-checks?jobId="+job).body().contains("Đã lưu kết quả QC thành công."),"Success message is consumed once");
                    String list=checker.get("/quality-checks?status="+outcome+"&q=JOB-"+job).body();
                    assertTrue(list.contains(code));
                    assertTrue(list.contains("1 phiếu"));
                    Matcher detail=Pattern.compile("href=\"([^\"]+)\"[^>]*>Chi tiết</a>").matcher(list);
                    assertTrue(detail.find());
                    String detailUrl=detail.group(1).replace("&amp;","&");
                    assertTrue(detailUrl.startsWith("/carcare/quality-checks?"));
                    assertEquals(200,checker.get(detailUrl.substring("/carcare".length())).statusCode());
                    assertFalse(checker.get("/quality-checks?status="+("PASSED".equals(outcome)?"REWORK_REQUIRED":"PASSED")+"&q=JOB-"+job).body().contains(code));
                    assertEquals(400,checker.post("/quality-checks",review).statusCode());
                    assertEquals(++resultCount,rows(c,"SELECT qc_id FROM quality_checks WHERE job_id=?",job).size());
                    assertEquals(400,checker.post("/jobs",Map.of("action","completeItem","jobId",""+job,"itemId",""+item,"result","Not assigned","csrfToken",checker.csrf())).statusCode());
                    if ("REWORK_REQUIRED".equals(outcome)) {
                        for(String action:List.of("start","completeItem","submitQC")) {
                            assertEquals(302,worker.post("/jobs",Map.of("action",action,"jobId",""+job,"itemId",""+item,"result","Reworked","csrfToken",workerToken)).statusCode(),action);
                        }
                        assertTrue(checker.get("/quality-checks?jobId="+job).body().contains("Lưu kết quả QC"));
                    }
                }
            } finally {
                if(addedCustomerRole) execute(c,"DELETE FROM user_roles WHERE user_id=4 AND role_id IN (SELECT role_id FROM roles WHERE role_name='CUSTOMER')");
                if(job>0) {
                    execute(c,"DELETE FROM audit_logs WHERE entity_type IN ('JOB_CARD','QC') AND entity_id=?",String.valueOf(job));
                    execute(c,"DELETE FROM quality_checks WHERE job_id=?",job);execute(c,"DELETE FROM job_card_services WHERE job_id=?",job);
                    execute(c,"DELETE FROM vehicle_inspections WHERE job_id=?",job);execute(c,"DELETE FROM job_cards WHERE job_id=?",job);
                }
                if(booking>0) {
                    execute(c,"DELETE FROM notifications WHERE title LIKE ?","%Job #"+job+"%");
                    execute(c,"DELETE FROM booking_history WHERE booking_id=?",booking);execute(c,"DELETE FROM assignments WHERE booking_id=?",booking);
                    execute(c,"DELETE FROM booking_services WHERE booking_id=?",booking);execute(c,"DELETE FROM bookings WHERE booking_id=?",booking);
                }
                if(workerId>0) {execute(c,"DELETE FROM staff WHERE user_id=?",workerId);execute(c,"DELETE FROM employees WHERE user_id=?",workerId);execute(c,"DELETE FROM users WHERE user_id=?",workerId);}
                if(bay>0)execute(c,"DELETE FROM service_bays WHERE bay_id=?",bay);
            }
        }
    }

    @Test void jspAndFilterRoleMatrixAndQcIdentity() throws Exception {
        int booking=0,job=0,temporaryUser=0,invoice=0;
        try(Connection c=DBContext.getConnection()) {
            try {
                Map<String,Object> vehicle=one(c,"SELECT TOP 1 vehicle_id,customer_id FROM vehicles ORDER BY vehicle_id");
                int service=number(one(c,"SELECT TOP 1 service_id FROM services WHERE status='ACTIVE' AND bay_type='WASHING' ORDER BY service_id"),"service_id");
                int tech=number(one(c,"SELECT staff_id FROM staff WHERE user_id=4"),"staff_id");
                int manager=number(one(c,"SELECT staff_id FROM staff WHERE user_id=2"),"staff_id");
                String fixtureCode="HTTP-"+UUID.randomUUID().toString().substring(0,8);
                booking=insertKey(c,"INSERT INTO bookings(booking_code,customer_id,vehicle_id,booking_time,status) VALUES (?,?,?,CURRENT_TIMESTAMP,'IN_PROGRESS')",fixtureCode,vehicle.get("customer_id"),vehicle.get("vehicle_id"));
                int assignment=insertKey(c,"INSERT INTO assignments(booking_id,bay_id,technician_id,start_time,estimated_end_time,status) VALUES (?,1,?,CURRENT_TIMESTAMP,DATEADD(minute,30,CURRENT_TIMESTAMP),'COMPLETED')",booking,tech);
                job=insertKey(c,"INSERT INTO job_cards(booking_id,assignment_id,status) VALUES (?,?,'QC_PENDING')",booking,assignment);
                int item=insertKey(c,"INSERT INTO job_card_services(job_id,service_id,final_price,status) VALUES (?,?,100,'COMPLETED')",job,service);
                Session technician=new Session(base,"technician","Tech@123");
                Session supervisor=new Session(base,"manager","Manager@123");
                Session desk=new Session(base,"receptionist","Recept@123");
                Session customer=new Session(base,"customer","Cust@123");
                Session admin=new Session(base,"admin","Admin@123");
                String temporaryName="http_"+UUID.randomUUID().toString().substring(0,8);
                com.carcare.dal.UserDAO users=new com.carcare.dal.UserDAO();
                int managerRole=number(one(c,"SELECT role_id FROM roles WHERE role_name='MANAGER'"),"role_id");
                int technicianRole=number(one(c,"SELECT role_id FROM roles WHERE role_name='TECHNICIAN'"),"role_id");
                String phone="09"+String.valueOf(System.nanoTime()).substring(5,13);
                assertNull(users.createUserByAdmin(temporaryName,"Test@123",temporaryName,temporaryName+"@http.test",phone,managerRole,"ACTIVE"));
                temporaryUser=users.findByUsernameOrEmail(temporaryName).getUserId();
                Session changedRole=new Session(base,temporaryName,"Test@123");
                assertEquals(200,changedRole.get("/staff").statusCode());
                assertNull(users.updateUserByAdmin(temporaryUser,temporaryName,temporaryName+"@http.test",phone,technicianRole,"ACTIVE",null));
                assertEquals(403,changedRole.get("/staff").statusCode(),"Role revocation must apply to an existing session");
                assertTrue(admin.get("/jobs?jobId="+job).body().contains(fixtureCode),"Tomcat must use the same disposable database as DB_URL");
                Map<Session,List<String>> pages=Map.of(
                        admin,List.of("/users","/staff","/settings","/services","/bays","/bookings","/dispatch","/checkin","/jobs","/invoices","/payments","/reviews","/notifications"),
                        supervisor,List.of("/staff","/settings","/bays","/dispatch"),
                        desk,List.of("/customers","/vehicles","/bookings","/invoices","/checkin"),
                        customer,List.of("/customers","/vehicles","/bookings","/invoices","/reviews","/notifications","/services"),
                        technician,List.of("/jobs","/inspections","/quality-checks","/additional-services"));
                for(var entry:pages.entrySet())for(String page:entry.getValue()) assertEquals(200,entry.getKey().get(page).statusCode(),page);
                for(String route:List.of("/users","/staff","/settings","/bays","/dispatch","/checkin","/payments","/invoices")) {
                    assertEquals(403,technician.post(route,Map.of("action","create","csrfToken",technician.csrf())).statusCode(),route);
                }
                for(String route:List.of("/dispatch","/checkin","/jobs","/quality-checks","/payments","/invoices","/staff","/settings")) {
                    assertEquals(403,customer.post(route,Map.of("action","review","jobId",""+job,"csrfToken",customer.csrf())).statusCode(),route);
                }
                assertEquals(403,customer.get("/staff;anything.css").statusCode());
                assertEquals(403,customer.post("/settings;anything.png",Map.of("action","hours","csrfToken",customer.csrf())).statusCode());
                String techPage=technician.get("/jobs?jobId="+job).body();
                assertFalse(techPage.contains("Lưu kết quả QC"));
                assertFalse(techPage.contains("name=\"action\" value=\"upload\""));
                String managerPage=supervisor.get("/jobs?jobId="+job).body();
                assertTrue(managerPage.contains("Lưu kết quả QC"));
                assertFalse(managerPage.contains("name=\"checkerId\""));
                assertTrue(managerPage.contains("readonly"));
                assertFalse(desk.get("/jobs?jobId="+job).body().contains("Lưu kết quả QC"));
                Map<String,String> qc=new HashMap<>(Map.of("action","review","jobId",""+job,"checkerId",""+manager,"passed",""+item,"reviewed",""+item,"csrfToken",technician.csrf()));
                assertEquals(400,technician.post("/quality-checks",qc).statusCode());
                qc.put("csrfToken",desk.csrf());assertEquals(400,desk.post("/quality-checks",qc).statusCode());
                assertTrue(rows(c,"SELECT qc_id FROM quality_checks WHERE job_id=?",job).isEmpty());
                assertEquals("QC_PENDING",one(c,"SELECT status FROM job_cards WHERE job_id=?",job).get("status"));
                qc.put("csrfToken",supervisor.csrf());qc.put("checkerId",""+tech);
                assertEquals(302,supervisor.post("/quality-checks",qc).statusCode());
                assertEquals(manager,number(one(c,"SELECT checker_id FROM quality_checks WHERE job_id=?",job),"checker_id"),"Posted checker ID must be ignored; identity comes from the session");
                assertEquals(400,supervisor.post("/quality-checks",qc).statusCode());
                assertEquals(1,rows(c,"SELECT qc_id FROM quality_checks WHERE job_id=?",job).size());
                assertFalse(supervisor.get("/jobs?jobId="+job).body().contains("Lưu kết quả QC"));
                assertEquals(403,supervisor.post("/quality-checks",Map.of("action","review","jobId",""+job)).statusCode());
                String checkin=desk.get("/checkin?bookingId="+booking).body();
                assertFalse(checkin.contains("name=\"inspectorId\""));
                assertFalse(checkin.contains("Xác nhận tiếp nhận và tạo thẻ"));
                invoice=insertKey(c,"INSERT INTO invoices(booking_id,subtotal,discount_amount,tax_amount,total_amount,status) VALUES (?,100,0,0,100,'UNPAID')",booking);
                String invoicePage=desk.get("/invoices?action=detail&id="+invoice).body();
                Matcher requestId=Pattern.compile("name=\"paymentRequestId\"\\s+value=\"([^\"]+)\"").matcher(invoicePage);assertTrue(requestId.find());
                Map<String,String> cash=Map.of("invoiceId",""+invoice,"paymentMethod","CASH","amount","1","paymentRequestId",requestId.group(1),"csrfToken",desk.csrf(),"collectorId","1");
                assertEquals(302,desk.post("/payments",cash).statusCode());
                assertEquals(302,desk.post("/payments",cash).statusCode());
                assertEquals(1,rows(c,"SELECT payment_id FROM payments WHERE invoice_id=?",invoice).size(),"Replayed cash form must not create a second payment");
                assertEquals(3,number(one(c,"SELECT actor_user_id FROM audit_logs WHERE entity_type='INVOICE' AND entity_id=? AND action_name='PAYMENT_RECEIVED'",String.valueOf(invoice)),"actor_user_id"));
                assertFalse(desk.get("/invoices?action=detail&id="+invoice).body().contains("name=\"action\" value=\"handover\""));
                assertEquals(302,desk.post("/payments",Map.of("invoiceId",""+invoice,"paymentMethod","BANK_TRANSFER","amount","99","transactionReference","HTTP-FULL-"+fixtureCode,"csrfToken",desk.csrf())).statusCode());
                assertTrue(desk.get("/invoices?action=detail&id="+invoice).body().contains("name=\"action\" value=\"handover\""));
                HttpResponse<String> handedOver=desk.post("/invoices",Map.of("action","handover","invoiceId",""+invoice,"handoverNote","Delivered","csrfToken",desk.csrf()));
                assertEquals(302,handedOver.statusCode());
                String invoiceLocation=handedOver.headers().firstValue("Location").orElseThrow();
                assertEquals(200,desk.get(invoiceLocation.substring("/carcare".length())).statusCode());
                assertEquals("COMPLETED",one(c,"SELECT status FROM bookings WHERE booking_id=?",booking).get("status"));
                assertTrue(desk.get("/invoices?keyword="+fixtureCode+"&status=PAID").body().contains(fixtureCode));
                assertEquals(200,customer.get("/invoices?action=detail&id="+invoice).statusCode());
                assertTrue(customer.get("/bookings?keyword="+fixtureCode+"&status=COMPLETED").body().contains(fixtureCode));
                Map<String,String> feedback=Map.of("bookingId",""+booking,"rating","5","comment","Complete HTTP lifecycle","csrfToken",customer.csrf());
                assertEquals(302,customer.post("/reviews",feedback).statusCode());
                assertEquals(200,customer.get("/reviews").statusCode());
                assertTrue(customer.get("/reviews").body().contains("Complete HTTP lifecycle"));
                assertEquals(302,customer.post("/reviews",feedback).statusCode());
                assertEquals(1,rows(c,"SELECT review_id FROM reviews WHERE booking_id=?",booking).size());
            } finally {
                if(booking>0) {
                    execute(c,"DELETE FROM audit_logs WHERE entity_type='REVIEW' AND entity_id IN (SELECT CONVERT(varchar(64),review_id) FROM reviews WHERE booking_id=?)",booking);
                    execute(c,"DELETE FROM reviews WHERE booking_id=?",booking);
                    execute(c,"DELETE FROM booking_history WHERE booking_id=?",booking);
                }
                if(invoice>0) {
                    execute(c,"DELETE FROM audit_logs WHERE entity_type='INVOICE' AND entity_id=?",String.valueOf(invoice));
                    execute(c,"DELETE FROM payments WHERE invoice_id=?",invoice);execute(c,"DELETE FROM invoices WHERE invoice_id=?",invoice);
                }
                if(temporaryUser>0) {
                    execute(c,"DELETE FROM staff WHERE user_id=?",temporaryUser);execute(c,"DELETE FROM employees WHERE user_id=?",temporaryUser);execute(c,"DELETE FROM users WHERE user_id=?",temporaryUser);
                }
                if(job>0) {
                    execute(c,"DELETE FROM audit_logs WHERE entity_type IN ('JOB_CARD','QC') AND entity_id=?",String.valueOf(job));
                    execute(c,"DELETE FROM quality_checks WHERE job_id=?",job);execute(c,"DELETE FROM job_card_services WHERE job_id=?",job);execute(c,"DELETE FROM job_cards WHERE job_id=?",job);
                }
                if(booking>0) {
                    execute(c,"DELETE FROM notifications WHERE title LIKE ?","%Job #"+job+"%");
                    execute(c,"DELETE FROM assignments WHERE booking_id=?",booking);execute(c,"DELETE FROM bookings WHERE booking_id=?",booking);
                }
            }
        }
    }

    @Test void qcPaginationKeepsFilterSearchAndDetailReturnContext() throws Exception {
        String prefix="QCHTML-"+UUID.randomUUID().toString().substring(0,8);
        try(Connection c=DBContext.getConnection()) {
            try {
                execute(c,"DECLARE @i int=1,@b int,@j int; WHILE @i<=12 BEGIN "
                        + "INSERT INTO bookings(booking_code,customer_id,vehicle_id,booking_time,status) VALUES (CONCAT(?,@i),1,1,CURRENT_TIMESTAMP,'IN_PROGRESS'); SET @b=SCOPE_IDENTITY(); "
                        + "INSERT INTO job_cards(booking_id,status) VALUES (@b,'QC_PASSED'); SET @j=SCOPE_IDENTITY(); "
                        + "INSERT INTO quality_checks(job_id,checker_id,status,notes) VALUES (@j,11,'PASSED','HTTP page fixture'); SET @i=@i+1; END",prefix);
                Session checker=new Session(base,"technician","Tech@123");
                String page1=checker.get("/quality-checks?status=PASSED&q="+prefix).body();
                assertTrue(page1.contains("12 phiếu · Trang 1/2"));
                assertFalse(page1.contains("data-paginate=\"10\""));
                Matcher next=Pattern.compile("rel=\"next\" href=\"([^\"]+)\"").matcher(page1);
                assertTrue(next.find());String nextUrl=next.group(1).replace("&amp;","&");
                assertTrue(nextUrl.contains("status=PASSED"));assertTrue(nextUrl.contains("q="+prefix));assertTrue(nextUrl.contains("page=2"));
                HttpResponse<String> page2=checker.get(nextUrl.substring("/carcare".length()));
                assertEquals(200,page2.statusCode());assertTrue(page2.body().contains("12 phiếu · Trang 2/2"));
                assertTrue(page2.body().contains(prefix+"1"));
                Matcher detail=Pattern.compile("href=\"([^\"]+)\"[^>]*>Chi tiết</a>").matcher(page2.body());assertTrue(detail.find());
                String detailUrl=detail.group(1).replace("&amp;","&");assertTrue(detailUrl.contains("page=2"));
                HttpResponse<String> result=checker.get(detailUrl.substring("/carcare".length()));assertEquals(200,result.statusCode());
                Matcher back=Pattern.compile("href=\"([^\"]+)\"[^>]*>Danh sách QC</a>").matcher(result.body());assertTrue(back.find());
                String backUrl=back.group(1).replace("&amp;","&");
                assertTrue(backUrl.contains("status=PASSED"));assertTrue(backUrl.contains("q="+prefix));assertTrue(backUrl.contains("page=2"));
                assertTrue(checker.get(backUrl.substring("/carcare".length())).body().contains("12 phiếu · Trang 2/2"));
                assertEquals(400,checker.get("/quality-checks?status=INVALID").statusCode());
                assertEquals(400,checker.get("/quality-checks?page=bad").statusCode());
            } finally {
                execute(c,"DELETE FROM quality_checks WHERE job_id IN (SELECT j.job_id FROM job_cards j JOIN bookings b ON b.booking_id=j.booking_id WHERE b.booking_code LIKE ?)",prefix+"%");
                execute(c,"DELETE FROM job_cards WHERE booking_id IN (SELECT booking_id FROM bookings WHERE booking_code LIKE ?)",prefix+"%");
                execute(c,"DELETE FROM bookings WHERE booking_code LIKE ?",prefix+"%");
            }
        }
    }
}
