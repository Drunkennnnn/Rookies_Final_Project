package stu.admin.event;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationAdapter;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/** Shared entry points for the dedicated event UI and the generic admin board. */
@Service("adminEventOperations")
public class AdminEventOperations {
    private static final Log log = LogFactory.getLog(AdminEventOperations.class);
    @Resource(name="adminEventService") private AdminEventService events;
    @Resource(name="eventFileService") private EventFileService files;
    @Resource(name="eventFileDao") private EventFileDao dao;
    @Resource(name="eventSharedStorage") private EventSharedStorage storage;
    @Resource(name="orderTransactionTemplate") private TransactionTemplate transactions;

    private static class SaveFailure extends RuntimeException {
        private static final long serialVersionUID = 1L;
        SaveFailure(Exception cause) { super(cause); }
    }
    public void save(Map<String,Object> input, HttpServletRequest request, MultipartFile file) throws Exception {
        if (!EventSharedStorage.validId(input.get("EVENT_NO")))
            throw new IllegalArgumentException("이벤트 번호를 확인해 주세요.");
        String type = String.valueOf(input.get("TYPE"));
        if (!"insert".equals(type) && !"modify".equals(type))
            throw new IllegalArgumentException("작업 유형을 확인해 주세요.");
        boolean attach = files.hasUpload(file);
        if (attach) files.validateUpload(file);
        try {
            transactions.execute(status -> {
                if ("modify".equals(type) && dao.lockEvent(input.get("EVENT_NO")) == null)
                    throw new IllegalArgumentException("이벤트가 없거나 삭제되었습니다.");
                try {
                    events.adminEventInU(input,request);
                    if (attach) files.upload(input.get("EVENT_NO"),file);
                } catch (RuntimeException error) { throw error; }
                catch (Exception error) { throw new SaveFailure(error); }
                return null;
            });
        } catch (SaveFailure error) { throw (Exception)error.getCause(); }
    }

    public static class DeleteResult {
        private boolean deleted;
        private boolean found;
        private final List<String> pending = new ArrayList<>();
        public boolean isDeleted() { return deleted; }
        public String getMessage() {
            if (!deleted) return found ? "이벤트 삭제 트랜잭션의 완료 여부를 확인해 주세요."
                : "이미 삭제되었거나 존재하지 않는 이벤트입니다.";
            if (pending.isEmpty()) return "이벤트와 첨부정보를 삭제하고 첨부 원본을 정리했습니다.";
            return "이벤트와 첨부정보는 삭제했습니다. 원본 수동 확인 필요 FILE_NO: " + String.join(", ",pending);
        }
    }
    public DeleteResult delete(Object eventNo) {
        if (!EventSharedStorage.validId(eventNo)) throw new IllegalArgumentException("이벤트 번호를 확인해 주세요.");
        return transactions.execute(status -> {
            final DeleteResult result = new DeleteResult();
            if (dao.lockEvent(eventNo) == null) return result;
            result.found=true;
            Map<String,Object> query = new HashMap<>();
            query.put("EVENT_NO",eventNo); query.put("ADMINISTRATOR",true);
            final List<Map<String,Object>> attachments = dao.list(query);
            if (dao.deleteAttachments(eventNo) != attachments.size())
                throw new IllegalStateException("첨부정보 삭제 건수가 일치하지 않습니다.");
            if (dao.deleteEvent(eventNo) != 1)
                throw new IllegalStateException("이벤트 삭제 건수가 일치하지 않습니다.");
            // Never remove originals before the database commit has succeeded.
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter() {
                @Override public void afterCommit() {
                    result.deleted = true;
                    for (Map<String,Object> attachment : attachments) {
                        if (!storage.removeOwned(attachment,eventNo)) {
                            String fileNo = String.valueOf(attachment.get("FILE_NO"));
                            result.pending.add(fileNo);
                            log.warn("Event deletion committed; attachment cleanup pending: EVENT_NO=" + eventNo + ", FILE_NO=" + fileNo);
                        }
                    }
                }
                @Override public void afterCompletion(int completion) {
                    if (completion == TransactionSynchronization.STATUS_UNKNOWN)
                        log.warn("Event deletion commit outcome requires reconciliation: EVENT_NO=" + eventNo);
                }
            });
            return result;
        });
    }
}
