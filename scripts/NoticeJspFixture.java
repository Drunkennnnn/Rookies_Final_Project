import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.servlet.*;
import javax.servlet.http.*;
import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;

/** Loopback JSP rendering only. No application context, DB, or external calls. */
public class NoticeJspFixture {
    public static void main(String[] args) throws Exception {
        Tomcat tc=new Tomcat(); tc.setBaseDir(args[0]); tc.setPort(0);
        tc.getConnector().setProperty("address","127.0.0.1");
        Context ctx=tc.addWebapp("/fixture",args[1]);
        ctx.setParentClassLoader(NoticeJspFixture.class.getClassLoader());
        Tomcat.addServlet(ctx,"fixture",new HttpServlet() {
            protected void service(HttpServletRequest req,HttpServletResponse res) throws IOException,ServletException {
                HttpSession session=req.getSession();
                session.setAttribute("SESSION_NO",14); session.setAttribute("SESSION_NAME","customer");
                if ("admin".equals(req.getParameter("identity"))) {
                    session.setAttribute("ADMIN_SESSION_NO",91); session.setAttribute("ADMIN_SESSION_ROLE","ADMIN");
                } else {
                    session.removeAttribute("ADMIN_SESSION_NO"); session.removeAttribute("ADMIN_SESSION_ROLE");
                    if ("customer-admin-name".equals(req.getParameter("identity"))) session.setAttribute("SESSION_NAME","admin");
                }
                Map<String,Object> map=new HashMap<>();
                map.put("NOTICE_NO",101); map.put("NOTICE_TITLE","Fixture notice");
                map.put("NOTICE_CONTENT","Fixture content"); map.put("NOTICE_DATE","2026.10.29");
                req.setAttribute("map",map);
                String page=req.getParameter("page");
                if (!Arrays.asList("List","Detail","Write","Update").contains(page)) { res.sendError(400); return; }
                req.getRequestDispatcher("/WEB-INF/views/board/notice"+page+".jsp").forward(req,res);
            }
        });
        ctx.addServletMappingDecoded("/render","fixture"); tc.start();
        Files.write(Paths.get(args[0],"port.txt"),String.valueOf(tc.getConnector().getLocalPort()).getBytes("UTF-8"));
        tc.getServer().await();
    }
}
