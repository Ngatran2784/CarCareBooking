package test;

import static model.dao.JobDAO.*;
import static org.junit.jupiter.api.Assertions.*;

import common.DBContext;
import model.dao.*;

import java.sql.Connection;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

@EnabledIfEnvironmentVariable(named="CARCARE_DB_TESTS", matches="true")
class AccountAuthorizationDatabaseTest {
    @Test void concurrentLocksAndDemotionCannotRemoveLastActiveAdministrator() throws Exception {
        try(Connection c=DBContext.getConnection()) {
            List<Map<String,Object>> admins=rows(c,"SELECT u.* FROM users u JOIN roles r ON r.role_id=u.role_id WHERE r.role_name='ADMIN' AND u.status='ACTIVE' ORDER BY u.user_id");
            assertTrue(admins.size()>=2,"Seed two administrators in the disposable test database");
            ExecutorService pool=Executors.newFixedThreadPool(2);
            try {
                for(int i=2;i<admins.size();i++)execute(c,"UPDATE users SET status='INACTIVE' WHERE user_id=?",admins.get(i).get("user_id"));
                int first=number(admins.get(0),"user_id"), second=number(admins.get(1),"user_id");
                CountDownLatch ready=new CountDownLatch(1);
                Future<Boolean> a=pool.submit(()->{ready.await();return new UserDAO().updateStatus(first,"LOCKED");});
                Future<Boolean> b=pool.submit(()->{ready.await();return new UserDAO().updateStatus(second,"LOCKED");});
                ready.countDown();
                assertNotEquals(a.get(20,TimeUnit.SECONDS),b.get(20,TimeUnit.SECONDS));
                List<Map<String,Object>> remaining=rows(c,"SELECT u.* FROM users u JOIN roles r ON r.role_id=u.role_id WHERE r.role_name='ADMIN' AND u.status='ACTIVE'");
                assertEquals(1,remaining.size());
                Map<String,Object> last=remaining.get(0);int uid=number(last,"user_id");
                int tech=number(one(c,"SELECT role_id FROM roles WHERE role_name='TECHNICIAN'"),"role_id");
                assertNotNull(new UserDAO().updateUserByAdmin(uid,(String)last.get("full_name"),(String)last.get("email"),(String)last.get("phone"),tech,"ACTIVE",null));
                assertTrue(new UserDAO().authorizationById(uid).hasRole("ADMIN"));
            } finally {
                pool.shutdownNow();
                for(Map<String,Object> admin:admins)execute(c,"UPDATE users SET status=? WHERE user_id=?",admin.get("status"),admin.get("user_id"));
            }
        }
    }
}
