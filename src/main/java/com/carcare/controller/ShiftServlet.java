package com.carcare.controller;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import jakarta.servlet.ServletException;
import java.io.IOException;
@WebServlet(name="ShiftServlet",urlPatterns="/shifts")
public class ShiftServlet extends CatalogSupport {
 protected void doGet(HttpServletRequest r,HttpServletResponse s)throws ServletException,IOException{try{if(!manager(r)){s.sendError(403);return;}var from=java.time.LocalDate.parse(r.getParameter("from")==null?java.time.LocalDate.now().toString():r.getParameter("from"));int days="day".equals(r.getParameter("period"))?1:7;r.setAttribute("from",from.toString());r.setAttribute("shifts",dao.rows("SELECT w.*,e.full_name FROM work_shifts w JOIN staff st ON st.staff_id=w.staff_id JOIN employees e ON e.employee_id=st.employee_id WHERE shift_date>=? AND shift_date<? ORDER BY shift_date,start_time",from,from.plusDays(days)));r.setAttribute("technicians",dao.rows("SELECT s.staff_id,e.full_name FROM staff s JOIN employees e ON e.employee_id=s.employee_id WHERE e.status='ACTIVE'"));view(r,s,"staff/shifts");}catch(IllegalArgumentException e){s.sendError(400);}catch(java.sql.SQLException e){throw new ServletException(e);}}
 protected void doPost(HttpServletRequest r,HttpServletResponse s)throws IOException{if(!writeAllowed(r,s))return;try{dao.shift(num(r,"id"),num(r,"staff"),java.time.LocalDate.parse(val(r,"date",10)),java.time.LocalTime.parse(val(r,"start",8)),java.time.LocalTime.parse(val(r,"end",8)),choice(r,"status","SCHEDULED","ATTENDED","ABSENT"));result(r,s,"/shifts",null);}catch(Exception e){result(r,s,"/shifts",e);}}
}
