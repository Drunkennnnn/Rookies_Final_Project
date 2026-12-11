package stu.admin.event;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLEncoder;
import java.nio.file.AccessDeniedException;
import java.nio.file.NoSuchFileException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationAdapter;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

@Service("eventFileService")
public class EventFileService {
    private static final Log log = LogFactory.getLog(EventFileService.class);
    @Resource(name="eventFileDao") private EventFileDao dao;
    @Resource(name="eventSharedStorage") private EventSharedStorage storage;
    @Resource(name="orderTransactionTemplate") private TransactionTemplate transactions;

    private Map<String,Object> parameters(Map<String,Object> input, boolean administrator) {
        Map<String,Object> result = new HashMap<>();
        result.put("EVENT_NO", input.get("EVENT_NO"));
        result.put("FILE_NO", input.get("FILE_NO"));
        result.put("ADMINISTRATOR", administrator);
        return result;
    }
    public static boolean newLayout(Map<String,Object> row) {
        Object event = row.get("EVENT_NO"), file = row.get("FILE_NO");
        Object original = row.get("ORIGINAL_NAME");
        return "DISK".equals(row.get("STORAGE_TYPE"))
            && EventSharedStorage.validId(event) && EventSharedStorage.validId(file)
            && original instanceof String && EventSharedStorage.validName((String) original)
            && ("uploads/events/" + event + "/" + file + "/" + original).equals(row.get("STORED_NAME"));
    }
    public List<Map<String,Object>> list(Map<String,Object> input, boolean administrator) {
        Map<String,Object> params = parameters(input,administrator);
        if (!EventSharedStorage.validId(input.get("EVENT_NO"))) return java.util.Collections.emptyList();
        List<Map<String,Object>> rows = dao.list(params);
        for (Map<String,Object> row : rows) {
            row.remove("DOWNLOAD_PATH");
            row.remove("STORED_NAME"); row.remove("STORAGE_TYPE");
        }
        return rows;
    }
    public boolean hasUpload(MultipartFile file) {
        return file != null && (!file.isEmpty() || (file.getOriginalFilename() != null && !file.getOriginalFilename().isEmpty()));
    }
    public void validateUpload(MultipartFile file) { storage.originalName(file); }

    private static class FileFailure extends RuntimeException {
        private static final long serialVersionUID = 1L;
        FileFailure(IOException cause) { super(cause); }
    }
    public void upload(Object eventNo, MultipartFile file) throws IOException {
        if (!EventSharedStorage.validId(eventNo)) throw new IllegalArgumentException("이벤트 번호를 확인해 주세요.");
        validateUpload(file);
        try {
            transactions.execute(status -> {
                // All upload/delete entry points lock the parent first.
                if (dao.lockEvent(eventNo) == null) throw new IllegalArgumentException("이벤트가 없거나 삭제되었습니다.");
                final Map<String,Object> row = new HashMap<>();
                row.put("EVENT_NO",eventNo); row.put("FILE_NO",dao.nextId());
                final EventSharedStorage.StoredFile owned;
                try { owned = storage.save(row,file); }
                catch (IOException error) { throw new FileFailure(error); }
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter() {
                    @Override public void afterCompletion(int completion) {
                        if (completion == TransactionSynchronization.STATUS_ROLLED_BACK) {
                            try { owned.discard(); }
                            catch (IOException | RuntimeException error) {
                                log.warn("Event attachment rollback cleanup pending: EVENT_NO=" + eventNo + ", FILE_NO=" + row.get("FILE_NO"));
                            }
                        } else if (completion != TransactionSynchronization.STATUS_COMMITTED) {
                            // Commit outcome can be unknown after a connection failure. Keep the original.
                            log.warn("Event attachment commit outcome requires reconciliation: EVENT_NO=" + eventNo + ", FILE_NO=" + row.get("FILE_NO"));
                        }
                    }
                });
                if (dao.add(row) != 1) throw new IllegalStateException("첨부정보가 저장되지 않았습니다.");
                return null;
            });
        } catch (FileFailure error) { throw (IOException) error.getCause(); }
    }

    public void download(Map<String,Object> input, boolean administrator, HttpServletResponse response) throws IOException {
        if (!EventSharedStorage.validId(input.get("EVENT_NO")) || !EventSharedStorage.validId(input.get("FILE_NO"))) {
            response.sendError(400); return;
        }
        final Map<String,Object> row;
        try { row = dao.find(parameters(input,administrator)); }
        catch (DataAccessException error) { response.sendError(503); return; }
        if (row == null) { response.sendError(404); return; }
        try {
            String name;
            long size;
            InputStream source;
            if ("BUNDLED".equals(row.get("STORAGE_TYPE"))) {
                String stored = String.valueOf(row.get("STORED_NAME"));
                if (!stored.matches("[A-Za-z0-9_.-]+") || !EventSharedStorage.validName(stored)) { response.sendError(404); return; }
                URL resource = getClass().getClassLoader().getResource("event-samples/" + stored);
                if (resource == null) { response.sendError(404); return; }
                URLConnection connection = resource.openConnection();
                size = connection.getContentLengthLong();
                source = connection.getInputStream();
                name = String.valueOf(row.get("ORIGINAL_NAME"));
            } else {
                if (!newLayout(row)) { response.sendError(404); return; } // Legacy local files are not silently reinterpreted.
                // The client supplies identifiers only; file/path parameters never choose a file.
                EventSharedStorage.Download actual = storage.openDownload(row.get("STORED_NAME").toString());
                size = actual.size();
                source = actual.content();
                name = actual.name();
            }
            try (InputStream content = source) {
                String encoded = URLEncoder.encode(name,"UTF-8").replace("+","%20");
                response.setContentType("application/octet-stream");
                response.setHeader("X-Content-Type-Options","nosniff");
                response.setHeader("Content-Disposition","attachment; filename=\"event-attachment\"; filename*=UTF-8''" + encoded);
                if (size >= 0) response.setHeader("Content-Length",Long.toString(size));
                byte[] buffer = new byte[8192];
                int count;
                while ((count = content.read(buffer)) != -1) response.getOutputStream().write(buffer,0,count);
                response.getOutputStream().flush();
            }
        } catch (IllegalArgumentException error) {
            if (!response.isCommitted()) { response.reset(); response.sendError(400); }
        } catch (SecurityException | AccessDeniedException error) {
            if (!response.isCommitted()) { response.reset(); response.sendError(403); }
        } catch (NoSuchFileException error) {
            if (!response.isCommitted()) { response.reset(); response.sendError(404); }
        } catch (IOException error) {
            if (!response.isCommitted()) { response.reset(); response.sendError(503); }
            else throw new IOException("Event attachment transfer interrupted.");
        }
    }
}
