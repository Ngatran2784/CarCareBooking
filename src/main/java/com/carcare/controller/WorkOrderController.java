package com.carcare.controller;

import com.carcare.model.User;
import com.carcare.service.WorkOrderService;
import com.carcare.service.WorkOrderRules;
import com.carcare.util.SecurityUtil;
import com.carcare.util.CsrfUtil;
import static com.carcare.dal.JobDAO.number;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.*;
import java.nio.file.*;
import java.sql.SQLException;
import java.util.*;
import java.util.logging.*;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/** Shared HTTP adapter for the check-in, job, inspection, additional and QC routes. */
public abstract class WorkOrderController extends HttpServlet {
    private static final Logger LOG=Logger.getLogger(WorkOrderController.class.getName());
    protected final WorkOrderService workflow=new WorkOrderService();
    private Path photoRoot() throws IOException {
        String root=getServletContext().getInitParameter("inspectionPhotoDirectory");
        Path path=root==null?Path.of(System.getProperty("catalina.base",System.getProperty("java.io.tmpdir")),"carcare-inspections"):Path.of(root);
        return Files.createDirectories(path.toAbsolutePath().normalize());
    }
    private int id(HttpServletRequest r,String key) { try { int n=Integer.parseInt(r.getParameter(key)); if(n>0)return n; }catch(RuntimeException ignored){} throw new IllegalArgumentException("Mã dữ liệu không hợp lệ: "+key); }
    private User user(HttpServletRequest r,HttpServletResponse s) throws IOException {
        User u=SecurityUtil.getCurrentUser(r);
        if(u==null) s.sendRedirect(r.getContextPath()+"/auth?action=login");
        return u;
    }
    private boolean allowed(User u,String path) {
        if("/additional-services".equals(path)) return workflow.frontDesk(u)||u.hasRole("TECHNICIAN")||u.hasRole("CUSTOMER");
        if("/checkin".equals(path)) return workflow.frontDesk(u);
        return workflow.frontDesk(u)||u.hasRole("TECHNICIAN");
    }
    @Override protected void doGet(HttpServletRequest r,HttpServletResponse s) throws ServletException,IOException {
        User u=user(r,s); if(u==null)return;
        String path=r.getServletPath();
        if(!allowed(u,path)) { s.sendError(403);return; }
        try {
            if("/inspections".equals(path) && "photo".equals(r.getParameter("action"))) { servePhoto(r,s,u);return; }
            r.setAttribute("csrfToken",CsrfUtil.getToken(r.getSession()));
            r.setAttribute("stateLabels",Map.ofEntries(
                Map.entry("CREATED","Chờ bắt đầu"),Map.entry("INSPECTING","Đang kiểm tra"),
                Map.entry("IN_SERVICE","Đang thi công"),Map.entry("QC_PENDING","Chờ kiểm định"),
                Map.entry("QC_PASSED","Đã đạt QC"),Map.entry("DONE","Đã hoàn tất"),
                Map.entry("PENDING","Chờ xử lý"),Map.entry("IN_PROGRESS","Đang thực hiện"),
                Map.entry("COMPLETED","Hoàn thành"),Map.entry("APPROVED","Đã đồng ý"),
                Map.entry("REJECTED","Đã từ chối"),Map.entry("CONFIRMED","Đã xác nhận"),
                Map.entry("CHECKED_IN","Đã tiếp nhận"),Map.entry("PASSED","Đạt"),
                Map.entry("FAILED","Không đạt"),Map.entry("REWORK_REQUIRED","Cần làm lại"),
                Map.entry("EMPTY","Cạn"),Map.entry("QUARTER","1/4 bình"),Map.entry("HALF","1/2 bình"),
                Map.entry("THREE_QUARTERS","3/4 bình"),Map.entry("FULL","Đầy bình")));

            if("/checkin".equals(path)) {
                r.setAttribute("bookings",workflow.search(r.getParameter("q"))); r.setAttribute("staffList",workflow.staffList());
                render(r,s,"checkin"); return;
            }
            if("/additional-services".equals(path) && u.hasRole("CUSTOMER")) {
                r.setAttribute("requests",workflow.customerRequests(u)); render(r,s,"additional-service");return;
            }
            if(r.getParameter("jobId")==null) { r.setAttribute("jobs",workflow.jobs(u)); render(r,s,"list");return; }
            int job=id(r,"jobId");
            Map<String,Object> detail=workflow.detail(job,u);
            r.setAttribute("job",detail); r.setAttribute("items",workflow.items(job,u));
            r.setAttribute("inspections",workflow.inspections(job,u)); r.setAttribute("photos",workflow.photos(job,u));
            r.setAttribute("requests",workflow.requests(job,u)); r.setAttribute("qualityChecks",workflow.quality(job,u));
            r.setAttribute("staffList",workflow.staffList()); r.setAttribute("services",workflow.serviceList());
            r.setAttribute("canWork",workflow.supervisor(u)||u.hasRole("TECHNICIAN"));
            render(r,s,"detail");
        } catch(IllegalArgumentException e) { s.sendError(400,e.getMessage()); }
          catch(SQLException e) { unavailable(s,e); }
    }
    private void render(HttpServletRequest r,HttpServletResponse s,String name) throws ServletException,IOException {
        r.getRequestDispatcher("/WEB-INF/views/job/"+name+".jsp").forward(r,s);
    }
    @Override protected void doPost(HttpServletRequest r,HttpServletResponse s) throws ServletException,IOException {
        User u=user(r,s); if(u==null)return;
        String path=r.getServletPath();
        if(!allowed(u,path)) {s.sendError(403);return;}
        List<Path> stored=new ArrayList<>(); boolean committed=false;
        try {
            // Parse once before CSRF lookup so Tomcat size failures produce a useful validation response.
            if(r.getContentType()!=null && r.getContentType().toLowerCase(Locale.ROOT).startsWith("multipart/form-data")) {
                try { r.getParts(); }
                catch(IllegalStateException | ServletException e) { s.sendError(400,"Ảnh tối đa 5 MB/tệp, tổng yêu cầu tối đa 22 MB.");return; }
            }
            if(!CsrfUtil.validateToken(r)) {s.sendError(403,"Phiên xác thực không hợp lệ. Vui lòng tải lại trang.");return;}
            String action=r.getParameter("action"); int job=0;
            if("/checkin".equals(path) && "receive".equals(action)) {
                int odo;
                try { odo=Integer.parseInt(r.getParameter("odometer")); } catch(RuntimeException e) {throw new IllegalArgumentException("ODO không hợp lệ.");}
                List<String> names=upload(r,stored);
                job=workflow.checkIn(id(r,"bookingId"),id(r,"inspectorId"),odo,r.getParameter("fuel"),r.getParameter("exterior"),r.getParameter("belongings"),names,u);
            } else if("/inspections".equals(path) && "upload".equals(action)) {
                job=id(r,"jobId"); List<String> names=upload(r,stored);workflow.addPhotos(job,names,u);
            } else if("/jobs".equals(path)) {
                job=id(r,"jobId");
                if("start".equals(action)) workflow.start(job,u);
                else if("completeItem".equals(action)) workflow.completeItem(job,id(r,"itemId"),r.getParameter("result"),u);
                else if("submitQC".equals(action)) workflow.submitQC(job,u);
                else throw new IllegalArgumentException("Hành động không hợp lệ.");
            } else if("/additional-services".equals(path)) {
                if("approve".equals(action)||"reject".equals(action)) workflow.approve(id(r,"requestId"),"approve".equals(action),u);
                else if("propose".equals(action)) {job=id(r,"jobId");workflow.propose(job,id(r,"serviceId"),r.getParameter("reason"),WorkOrderRules.price(r.getParameter("cost")),u);}
                else throw new IllegalArgumentException("Hành động không hợp lệ.");
            } else if("/quality-checks".equals(path) && "review".equals(action)) {
                job=id(r,"jobId"); workflow.qc(job,id(r,"checkerId"),ids(r,"passed"),ids(r,"reviewed"),r.getParameter("notes"),u);
            } else throw new IllegalArgumentException("Hành động không hợp lệ.");
            committed=true;
            SecurityUtil.setFlashMessage(r,"success","Đã lưu kết quả thành công.");
            s.sendRedirect(r.getContextPath()+(u.hasRole("CUSTOMER")?"/additional-services":"/jobs?jobId="+job));
        } catch(IllegalArgumentException | IllegalStateException e) {
            s.setStatus(400); r.setAttribute("workflowError",e.getMessage());
            doGet(r,s);
        } catch(SQLException e) {unavailable(s,e);}
        finally { if(!committed) for(Path file:stored) Files.deleteIfExists(file); }
    }
    private Set<Integer> ids(HttpServletRequest r,String key) {
        Set<Integer> values=new HashSet<>(); String[] raw=r.getParameterValues(key);
        if(raw!=null) for(String x:raw) { try {values.add(Integer.parseInt(x));}catch(NumberFormatException e){throw new IllegalArgumentException("Hạng mục QC không hợp lệ.");} }
        return values;
    }
    private List<String> upload(HttpServletRequest r,List<Path> stored) throws IOException,ServletException {
        if(r.getContentType()==null || !r.getContentType().toLowerCase(Locale.ROOT).startsWith("multipart/form-data")) return List.of();
        List<byte[]> images=new ArrayList<>(); List<String> formats=new ArrayList<>();
        for(Part part:r.getParts()) {
            if(!"photos".equals(part.getName()) || part.getSubmittedFileName()==null || part.getSubmittedFileName().isBlank()) continue;
            if(part.getSize()==0 || part.getSize()>5L*1024*1024 || images.size()>=10) throw new IllegalArgumentException("Tối đa 10 ảnh, mỗi ảnh từ 1 byte đến 5 MB.");
            byte[] bytes;
            try(InputStream in=part.getInputStream()) { bytes=in.readNBytes(5*1024*1024+1); }
            String format=validateImage(bytes,part.getContentType());
            images.add(bytes); formats.add(format);
        }
        List<String> names=new ArrayList<>(); Path root=photoRoot();
        for(int i=0;i<images.size();i++) {
            String name=UUID.randomUUID()+"."+formats.get(i); Path file=root.resolve(name);
            stored.add(file); Files.write(file,images.get(i),StandardOpenOption.CREATE_NEW);names.add(name);
        }
        return names;
    }
    public static String validateImage(byte[] bytes,String mime) throws IOException {
        if(bytes.length==0||bytes.length>5*1024*1024) throw new IllegalArgumentException("Ảnh vượt giới hạn 5 MB.");
        try(ImageInputStream stream=ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers=ImageIO.getImageReaders(stream);
            if(!readers.hasNext()) throw new IllegalArgumentException("Tệp không phải ảnh JPEG/PNG hợp lệ.");
            ImageReader reader=readers.next();
            try {
                reader.setInput(stream,true,true); String format=reader.getFormatName().toLowerCase(Locale.ROOT);
                boolean jpeg=format.equals("jpeg")||format.equals("jpg");
                if(!(jpeg?"image/jpeg".equals(mime):format.equals("png")&&"image/png".equals(mime))) throw new IllegalArgumentException("Chỉ chấp nhận JPEG/PNG đúng định dạng.");
                if((long)reader.getWidth(0)*reader.getHeight(0)>20000000) throw new IllegalArgumentException("Ảnh tối đa 20 triệu điểm ảnh.");
                if(reader.read(0)==null) throw new IllegalArgumentException("Ảnh bị hỏng.");
                return jpeg?"jpg":"png";
            } finally {reader.dispose();}
        } catch(javax.imageio.IIOException e) {throw new IllegalArgumentException("Ảnh bị hỏng.");}
    }
    private void servePhoto(HttpServletRequest r,HttpServletResponse s,User u) throws SQLException,IOException {
        Map<String,Object> photo=workflow.photo(id(r,"photoId"),u);
        String name=(String)photo.get("photo_url");
        if(name==null||!name.matches("[a-f0-9-]{36}\\.(jpg|png)")) {s.sendError(404);return;}
        Path root=photoRoot(),file=root.resolve(name).normalize();
        if(!file.getParent().equals(root)||!Files.isRegularFile(file)) {s.sendError(404);return;}
        s.setContentType(name.endsWith(".png")?"image/png":"image/jpeg");
        s.setHeader("X-Content-Type-Options","nosniff"); s.setHeader("Cache-Control","private, no-store");
        s.setContentLengthLong(Files.size(file)); Files.copy(file,s.getOutputStream());
    }
    private void unavailable(HttpServletResponse s,SQLException e) throws IOException {
        LOG.log(Level.SEVERE,"Work-order database operation failed",e);
        s.sendError(503,"Không thể lưu/đọc dữ liệu. Kiểm tra kết nối và migration 006 rồi thử lại.");
    }
}