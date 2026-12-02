package com.carcare.controller;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import jakarta.servlet.ServletException;
import java.io.IOException;
@WebServlet(name="ServiceServlet",urlPatterns="/services")
public class ServiceServlet extends CatalogSupport {
 protected void doGet(HttpServletRequest r,HttpServletResponse s)throws ServletException,IOException{try{var list=new com.carcare.dal.ServiceDAO().findAll();String q=optional(r,"q",100).toLowerCase(java.util.Locale.ROOT);String status=optional(r,"status",20);r.setAttribute("serviceList",list.stream().filter(x->(manager(r)||"ACTIVE".equals(x.getStatus()))&&(status.isEmpty()||status.equals(x.getStatus()))&&x.getServiceName().toLowerCase(java.util.Locale.ROOT).contains(q)).toList());if(manager(r))r.setAttribute("history",dao.rows("SELECT h.*,s.service_name FROM service_price_history h JOIN services s ON s.service_id=h.service_id ORDER BY history_id DESC"));view(r,s,"service/list");}catch(IllegalArgumentException e){s.sendError(400);}catch(java.sql.SQLException e){throw new ServletException(e);}}
 protected void doPost(HttpServletRequest r,HttpServletResponse s)throws IOException{if(!writeAllowed(r,s))return;try{var price=new java.math.BigDecimal(val(r,"price",15));int duration=num(r,"duration");if(price.signum()<0||price.scale()>2||price.compareTo(new java.math.BigDecimal("9999999999.99"))>0||duration<1||duration>1440)throw new IllegalArgumentException("Giá hoặc thời lượng không hợp lệ");dao.saveService(num(r,"id"),val(r,"name",100),optional(r,"description",5000),price,duration,choice(r,"status","ACTIVE","INACTIVE"),com.carcare.util.SecurityUtil.getCurrentUser(r).getUserId());result(r,s,"/services",null);}catch(Exception e){result(r,s,"/services",e);}}
}
