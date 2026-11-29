package com.carcare.service;
import com.carcare.model.AdditionalServiceRequest;
import com.carcare.model.User;
import java.sql.SQLException;

/** Compatibility facade for callers outside the servlet layer. */
public class AdditionalServiceManager {
    public boolean submitRequest(AdditionalServiceRequest request,User user) throws SQLException {
        if(request==null || user==null) return false;
        new WorkOrderService().propose(request.getJobId(),request.getServiceId(),request.getReason(),request.getEstimatedCost(),user);
        return true;
    }
    @Deprecated
    public boolean submitRequest(AdditionalServiceRequest request) {
        throw new UnsupportedOperationException("An authenticated user is required");
    }
}
