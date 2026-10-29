package stu.admin.main;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.TransactionStatus;

/** Order consistency only. Existing diagnostic access conditions are retained. */
@Service("orderProcessingService")
public class OrderProcessingService {
    @Resource(name="adminDao") private AdminDao adminDao;
    @Resource(name="orderTransactionTemplate") private TransactionTemplate transactions;

    public OrderProcessingResult process(final Object orderNo, final Object expectedState, final Object express) {
        final String no = orderNo == null ? "" : orderNo.toString();
        final String expected = expectedState == null ? "" : expectedState.toString();
        // Explicit business transitions; these are not inferred from numeric ordering.
        final String target;
        if ("0".equals(expected)) target = "1";
        else if ("1".equals(expected)) target = "2";
        else if ("2".equals(expected)) target = "3";
        else if ("3".equals(expected)) target = "4";
        else if ("4".equals(expected)) target = "5";
        else return OrderProcessingResult.INVALID_INPUT;
        if (!validOrderNo(no)) return OrderProcessingResult.INVALID_INPUT;
        final String invoice = express == null ? "" : express.toString().trim();
        if ("2".equals(expected) && (invoice.isEmpty()
                || invoice.getBytes(StandardCharsets.UTF_8).length > 20)) return OrderProcessingResult.INVALID_INPUT;

        return transactions.execute(new TransactionCallback<OrderProcessingResult>() {
            @Override public OrderProcessingResult doInTransaction(TransactionStatus status) {
                Map<String, Object> params = new HashMap<String, Object>();
                params.put("order_no", no);
                params.put("expected_state", expected);
                params.put("target_state", target);
                params.put("order_express", invoice);
                Map<String, Object> current = adminDao.processingOrder(params);
                OrderProcessingResult result = inspect(current, expected, target, invoice);
                if (result != null) return result;
                int rows = adminDao.updateProcessingOrder(params, "2".equals(expected));
                if (rows == 1) return OrderProcessingResult.UPDATED;
                if (rows != 0) throw new IllegalStateException("Unexpected order update count");
                // A concurrent customer/admin may have committed after the first read.
                result = inspect(adminDao.processingOrder(params), expected, target, invoice);
                return result == null ? OrderProcessingResult.CONFLICT : result;
            }
        });
    }

    public static boolean validOrderNo(String no) {
        return no != null && no.matches("[0-9]{1,38}") && !no.matches("0+");
    }

    private OrderProcessingResult inspect(Map<String, Object> row, String expected, String target, String invoice) {
        if (row == null) return OrderProcessingResult.NOT_FOUND;
        String state = String.valueOf(row.get("ORDER_STATE"));
        if (target.equals(state)) {
            if ("2".equals(expected) && !invoice.equals(String.valueOf(row.get("ORDER_EXPRESS"))))
                return OrderProcessingResult.CONFLICT;
            return OrderProcessingResult.ALREADY_PROCESSED;
        }
        return expected.equals(state) ? null : OrderProcessingResult.CONFLICT;
    }
}
