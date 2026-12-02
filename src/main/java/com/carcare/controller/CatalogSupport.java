package com.carcare.controller;
import com.carcare.dal.CatalogAdminDAO;
import com.carcare.util.*;
import jakarta.servlet.http.*;
import jakarta.servlet.ServletException;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
abstract class CatalogSupport extends HttpServlet {
 final CatalogAdminDAO dao=new CatalogAdminDAO();
 boolean manager(HttpServletRequest r){return SecurityUtil.hasRole(r,"ADMIN","MANAGER");}
 String val(HttpServletRequest r,String key,int max){String s=r.getParameter(key);if(s==null||s.trim().isEmpty()||s.trim().length()>max)throw new IllegalArgumentException("Dữ liệu không hợp lệ: "+key);return s.trim();}
 String optional(HttpServletRequest r,String key,int max){String s=r.getParameter(key);if(s==null)return "";if(s.length()>max)throw new IllegalArgumentException("Dữ liệu quá dài: "+key);return s.trim();}
 int num(HttpServletRequest r,String key){int n=Integer.parseInt(val(r,key,10));if(n<0)throw new IllegalArgumentException("Mã không hợp lệ");return n;}
 String choice(HttpServletRequest r,String key,String... values){String s=val(r,key,50);if(!List.of(values).contains(s))throw new IllegalArgumentException("Giá trị không hợp lệ");return s;}
 void view(HttpServletRequest r,HttpServletResponse s,String page)throws ServletException,IOException{r.setAttribute("canManage",manager(r));r.setAttribute("csrf",CsrfUtil.getToken(r.getSession()));r.getRequestDispatcher("/WEB-INF/views/"+page+".jsp").forward(r,s);}
 boolean writeAllowed(HttpServletRequest r,HttpServletResponse s)throws IOException{if(!manager(r)||!CsrfUtil.validateToken(r)){s.sendError(403);return false;}return true;}
 void result(HttpServletRequest r,HttpServletResponse s,String path,Exception e)throws IOException{if(e!=null)log("Catalog operation failed",e);SecurityUtil.setFlashMessage(r,e==null?"success":"danger",e==null?"Đã lưu thành công":e instanceof IllegalArgumentException?e.getMessage():"Không thể lưu dữ liệu. Kiểm tra dữ liệu và thử lại.");s.sendRedirect(r.getContextPath()+path);}
}
