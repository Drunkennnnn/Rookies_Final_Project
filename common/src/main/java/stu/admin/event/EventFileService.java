package stu.admin.event;

import java.io.InputStream;
import java.io.FileNotFoundException;
import java.net.URLEncoder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service("eventFileService")
public class EventFileService {
    @Resource(name="eventFileDao") private EventFileDao dao;

    private Map<String,Object> parameters(Map<String,Object> input, boolean administrator) {
        Map<String,Object> result = new HashMap<>();
        result.put("EVENT_NO", input.get("EVENT_NO"));
        result.put("FILE_NO", input.get("FILE_NO"));
        result.put("ADMINISTRATOR", administrator);
        return result;
    }
    public List<Map<String,Object>> list(Map<String,Object> input, boolean administrator) {
        return dao.list(parameters(input, administrator));
    }
    private Path directory() {
        return Paths.get(System.getProperty("stu.upload.directory", "D:/sts4File")).toAbsolutePath().normalize();
    }
    public void upload(Object eventNo, MultipartFile file) throws Exception {
        if (!dao.eventExists(eventNo)) throw new IllegalArgumentException("이벤트를 찾을 수 없습니다.");
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("첨부파일을 선택해 주세요.");
        if (file.getSize() > 10L * 1024 * 1024) throw new IllegalArgumentException("첨부파일은 10MB 이하로 등록해 주세요.");
        String original = file.getOriginalFilename();
        if (original == null) original = "attachment";
        original = original.replace('\\', '/');
        original = original.substring(original.lastIndexOf('/') + 1);
        if (original.isEmpty() || original.length() > 255) throw new IllegalArgumentException("파일명을 255자 이내로 지정해 주세요.");
        Path base = directory();
        Path folder = base.resolve("event-attachments");
        Files.createDirectories(folder);
        String stored = "event-attachments/" + UUID.randomUUID().toString() + ".bin";
        Path target = base.resolve(stored).normalize();
        file.transferTo(target.toFile());
        Map<String,Object> row = new HashMap<>();
        row.put("EVENT_NO", eventNo);
        row.put("ORIGINAL_NAME", original);
        row.put("STORED_NAME", stored);
        row.put("FILE_SIZE", file.getSize());
        try { dao.add(row); }
        catch (Exception error) { Files.deleteIfExists(target); throw error; }
    }
    public void download(Map<String,Object> input, boolean administrator, HttpServletResponse response) throws Exception {
        Map<String,Object> row = dao.find(parameters(input, administrator));
        if (row == null) { response.sendError(404); return; }
        String stored = String.valueOf(row.get("STORED_NAME"));
        InputStream stream;
        if ("BUNDLED".equals(String.valueOf(row.get("STORAGE_TYPE")))) {
            if (!stored.matches("[A-Za-z0-9_.-]+")) { response.sendError(404); return; }
            stream = getClass().getClassLoader().getResourceAsStream("event-samples/" + stored);
        } else {
            Path base = directory();
            Path target = base.resolve(stored).normalize();
            if (!target.startsWith(base) || !Files.isRegularFile(target)) { response.sendError(404); return; }
            stream = Files.newInputStream(target);
        }
        if (stream == null) { response.sendError(404); return; }
        try (InputStream content = stream) {
            String name = URLEncoder.encode(String.valueOf(row.get("ORIGINAL_NAME")), "UTF-8").replace("+", "%20");
            response.setContentType("application/octet-stream");
            response.setHeader("Content-Disposition", "attachment; filename=\"event-attachment\"; filename*=UTF-8''" + name);
            response.setHeader("Content-Length", String.valueOf(row.get("FILE_SIZE")));
            byte[] buffer = new byte[8192];
            int count;
            while ((count = content.read(buffer)) != -1) response.getOutputStream().write(buffer, 0, count);
            response.getOutputStream().flush();
        }
    }
}
