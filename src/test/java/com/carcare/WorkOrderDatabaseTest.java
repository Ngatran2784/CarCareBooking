package com.carcare;

import com.carcare.dal.DBContext;
import com.carcare.service.WorkOrderService;
import java.sql.Connection;
import java.util.*;
import static com.carcare.dal.JobDAO.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;

/** Opt in against a local seeded database initialized with 01_schema.sql and 02_seed_data.sql. Removes only its own fixture. */
@EnabledIfEnvironmentVariable(named="CARCARE_DB_TESTS",matches="true")
class WorkOrderDatabaseTest {
    @Test void paymentHandoverRequiresLatestPassingQcAndCompletedPricedItems() throws Exception {
        int booking=0,job=0;
        WorkOrderService service=new WorkOrderService();
        try(Connection c=DBContext.getConnection()) {
            try {
                Map<String,Object> vehicle=one(c,"SELECT vehicle_id,customer_id FROM vehicles ORDER BY vehicle_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
                Map<String,Object> catalog=one(c,"SELECT service_id FROM services WHERE status='ACTIVE' ORDER BY service_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY");
                int inspector=number(one(c,"SELECT staff_id FROM staff ORDER BY staff_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY"),"staff_id");
                booking=insertKey(c,"INSERT INTO bookings(booking_code,customer_id,vehicle_id,booking_time,status) VALUES (?,?,?,CURRENT_TIMESTAMP,'IN_PROGRESS')","IT"+UUID.randomUUID().toString().substring(0,12),vehicle.get("customer_id"),vehicle.get("vehicle_id"));
                job=insertKey(c,"INSERT INTO job_cards(booking_id,status) VALUES (?,'QC_PENDING')",booking);
                int line=insertKey(c,"INSERT INTO job_card_services(job_id,service_id,final_price,status,result) VALUES (?,?,123456.78,'COMPLETED','Completed fixture')",job,catalog.get("service_id"));
                final int bid=booking;
                assertThrows(IllegalArgumentException.class,()->service.handoverForInvoice(bid));
                execute(c,"INSERT INTO quality_checks(job_id,checker_id,status,checklist_result) VALUES (?,?,'REWORK_REQUIRED','Failed fixture')",job,inspector);
                assertThrows(IllegalArgumentException.class,()->service.handoverForInvoice(bid));
                execute(c,"INSERT INTO quality_checks(job_id,checker_id,status,checklist_result) VALUES (?,?,'PASSED','Passed fixture')",job,inspector);
                assertThrows(IllegalArgumentException.class,()->service.handoverForInvoice(bid));
                execute(c,"UPDATE job_cards SET status='QC_PASSED' WHERE job_id=?",job);
                List<Map<String,Object>> lines=service.handoverForInvoice(booking);
                assertEquals(1,lines.size());assertEquals("123456.78",lines.get(0).get("final_price").toString());
                execute(c,"UPDATE job_card_services SET status='PENDING' WHERE job_service_id=?",line);
                assertThrows(IllegalArgumentException.class,()->service.handoverForInvoice(bid));
            } finally {
                if(job>0) {
                    execute(c,"DELETE FROM quality_checks WHERE job_id=?",job);
                    execute(c,"DELETE FROM job_card_services WHERE job_id=?",job);
                    execute(c,"DELETE FROM job_cards WHERE job_id=?",job);
                }
                if(booking>0) execute(c,"DELETE FROM bookings WHERE booking_id=?",booking);
            }
        }
    }
}