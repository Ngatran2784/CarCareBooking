package com.carcare.controller;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import jakarta.servlet.ServletException;
import java.io.IOException;
@WebServlet(name="StaffServlet",urlPatterns="/staff")
public class StaffServlet extends CatalogSupport {
 protected void doGet(HttpServletRequest r,HttpServletResponse s)throws ServletException,IOException{try{if(!manager(r)){s.sendError(403);return;}r.setAttribute("staffList",new com.carcare.dal.StaffDAO().findAll());r.setAttribute("technicians",dao.rows("SELECT s.staff_id,e.full_name FROM staff s JOIN employees e ON e.employee_id=s.employee_id WHERE e.status='ACTIVE'"));r.setAttribute("services",new com.carcare.dal.ServiceDAO().findAll());r.setAttribute("skills",dao.rows("SELECT t.*,e.full_name,s.service_name FROM technician_skills t JOIN staff st ON st.staff_id=t.staff_id JOIN employees e ON e.employee_id=st.employee_id JOIN services s ON s.service_id=t.service_id"));view(r,s,"staff/list");}catch(IllegalArgumentException e){s.sendError(400);}catch(java.sql.SQLException e){throw new ServletException(e);}}
 protected void doPost(HttpServletRequest r,HttpServletResponse s)throws IOException{if(!writeAllowed(r,s))return;try{if("skill".equals(r.getParameter("action")))dao.skill(num(r,"staff"),num(r,"service"),choice(r,"level","BEGINNER","INTERMEDIATE","ADVANCED","EXPERT"));else dao.saveEmployee(num(r,"id"),num(r,"uid"),val(r,"code",20),val(r,"name",100),val(r,"phone",20),optional(r,"email",100),val(r,"position",50),choice(r,"status","ACTIVE","INACTIVE","OFF_DUTY"),com.carcare.util.SecurityUtil.hasRole(r,"ADMIN"));result(r,s,"/staff",null);}catch(Exception e){result(r,s,"/staff",e);}}
}
