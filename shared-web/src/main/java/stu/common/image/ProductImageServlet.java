package stu.common.image;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.support.WebApplicationContextUtils;
import org.springframework.web.servlet.FrameworkServlet;

/** Explicit /file/* mapping in both WARs. No dispatch to a JSP or to this servlet itself. */
public class ProductImageServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private ProductImageService images;
    @Override public void init() throws ServletException {
        // Services are discovered by the existing action DispatcherServlet's child scan.
        WebApplicationContext context = WebApplicationContextUtils.getWebApplicationContext(
                getServletContext(), FrameworkServlet.SERVLET_CONTEXT_PREFIX + "action");
        if (context == null) throw new ServletException("action application context is unavailable");
        images = context.getBean(ProductImageService.class);
    }
    private String name(HttpServletRequest request) {
        String path = request.getPathInfo();
        String name = path == null || path.length() < 2 ? null : path.substring(1);
        return ProductImageFormat.validName(name) ? name : null;
    }
    public static URL localResource(javax.servlet.ServletContext context, String name) throws IOException {
        if (!ProductImageFormat.validName(name)) return null;
        String real = context.getRealPath("/file");
        if (real != null) {
            Path base = Paths.get(real);
            if (!Files.isDirectory(base)) return null;
            base = base.toRealPath();
            Path file = base.resolve(name);
            if (!Files.isRegularFile(file)) return null;
            Path resolved = file.toRealPath();
            if (!resolved.startsWith(base)) return null;
            return resolved.toUri().toURL();
        }
        // Packed WAR resource, not an arbitrary filesystem path.
        return context.getResource("/file/" + name);
    }
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException { serve(request,response,false); }
    @Override protected void doHead(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException { serve(request,response,true); }

    private void serve(HttpServletRequest request, HttpServletResponse response, boolean head)
            throws ServletException, IOException {
        String name = name(request);
        if (name == null) { response.sendError(404); return; }
        try {
            if (images.write(name,(type,size,data) -> send(response,type,size,data,head))) return;
            URL local = localResource(getServletContext(),name);
            if (local == null) { response.sendError(404); return; }
            URLConnection connection = local.openConnection();
            connection.setUseCaches(false);
            try (InputStream data = connection.getInputStream()) {
                send(response,getServletContext().getMimeType(name),connection.getContentLengthLong(),data,head);
            }
        } catch (RuntimeException error) {
            // Never turn a DB outage into "not found" or silently fall back to stale files.
            throw new ServletException("이미지 조회 처리에 실패했습니다.",error);
        }
    }
    private void send(HttpServletResponse response, String type, long length, InputStream data, boolean head)
            throws IOException {
        // Legacy non-raster files are downloaded rather than interpreted by this new public endpoint.
        boolean inline = ProductImageFormat.inlineType(type);
        response.setContentType(inline ? type : "application/octet-stream");
        response.setHeader("X-Content-Type-Options","nosniff");
        if (!inline) response.setHeader("Content-Disposition","attachment; filename=\"file\"");
        response.setHeader("Cache-Control","no-cache");
        if (length >= 0) response.setHeader("Content-Length",Long.toString(length));
        if (head) return;
        byte[] buffer = new byte[8192];
        int n;
        while ((n=data.read(buffer)) != -1) response.getOutputStream().write(buffer,0,n);
    }
}
