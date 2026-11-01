package stu.admin.goods;

import static stu.admin.form.AdminFormValues.*;
import java.util.*;
import javax.annotation.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Physical deletion after related-record checks; missing foreign keys do not block it. */
@Service("adminGoodsDeletionService")
public class AdminGoodsDeletionService {
    @Resource(name="adminGoodsDao") private AdminGoodsDao dao;
    @Resource(name="orderTransactionTemplate") private TransactionTemplate transaction;

    public String delete(final String number) {
        if (!id(number)) return "상품 번호를 확인해 주세요.";
        try {
            return transaction.execute(status -> remove(number));
        } catch (DeleteConflict ex) {
            return "상품 구성이 변경되어 삭제를 취소했습니다. 다시 조회해 주세요.";
        } catch (DataIntegrityViolationException ex) {
            // The exception leaves the transaction callback first: all child deletes roll back.
            return "연결 기록이나 DB 제약으로 상품을 삭제하지 못했습니다. 관련 기록을 확인해 주세요.";
        } catch (PessimisticLockingFailureException ex) {
            return "상품을 다른 요청이 처리 중이라 삭제하지 못했습니다. 잠시 후 다시 시도해 주세요.";
        }
    }

    private String remove(String number) {
        if (dao.deleteOwnerSchema()!=1) return "테이블 소유 스키마가 확인되지 않아 삭제할 수 없습니다.";
        Map<String,Object> p=new HashMap<String,Object>(); p.put("IDX",number);
        if (dao.lockForDelete(p)==null) return "이미 삭제되었거나 존재하지 않는 상품입니다.";
        Set<String> tables=new HashSet<String>();
        for (Map<String,Object> table:dao.deleteTables()) tables.add(value(table,"TABLE_NAME"));
        Set<String> requiredTables=new HashSet<String>(Arrays.asList("GOODS","GOODS_ATTRIBUTE","GOODS_IMAGE","ORDER_DETAIL","REVIEW","GOODS_QNA","BASKET","GOODS_LIKE"));
        if (!tables.containsAll(requiredTables)) return "참조 확인에 필요한 테이블이 없어 삭제를 중단했습니다.";
        String ruleProblem=referenceRuleProblem(tables,dao.deleteForeignKeys());
        if (ruleProblem!=null) return ruleProblem;
        List<Map<String,Object>> options=dao.lockOptionsForDelete(p);
        List<Map<String,Object>> images=dao.lockImagesForDelete(p);
        p.put("hasReviewImages",tables.contains("REVIEW_IMAGE"));
        p.put("hasClaimHistory",tables.contains("CLAIM_HISTORY"));
        Map<String,Object> counts=dao.deleteReferences(p);
        String[][] labels={{"ORDERS","주문"},{"REVIEWS","리뷰"},{"QUESTIONS","상품 문의"},{"BASKETS","장바구니"},{"LIKES","찜"},{"REVIEW_IMAGES","리뷰 이미지"},{"CLAIMS","교환·환불 처리 이력"}};
        List<String> blockers=new ArrayList<String>();
        for (String[] label:labels) {
            Object count=counts.get(label[0]);
            if (!(count instanceof Number)) throw new IllegalStateException("상품 참조 확인 결과를 읽지 못했습니다.");
            if (((Number)count).longValue()>0) blockers.add(label[1]);
        }
        if (!blockers.isEmpty()) return String.join(", ",blockers)+" 기록이 연결되어 상품을 삭제할 수 없습니다.";
        if (dao.removeImages(p)!=images.size()) throw new DeleteConflict();
        if (dao.removeOptions(p)!=options.size()) throw new DeleteConflict();
        if (dao.removeProduct(p)!=1) throw new DeleteConflict();
        return "상품·옵션·이미지 DB 기록을 삭제했습니다. 실제 이미지 파일은 보존했습니다.";
    }

    private String referenceRuleProblem(Set<String> tables,List<Map<String,Object>> constraints) {
        Set<String> known=new HashSet<String>(Arrays.asList(
            "GOODS_ATTRIBUTE.GOODS_NO>GOODS.GOODS_NO", "GOODS_IMAGE.GOODS_NO>GOODS.GOODS_NO",
            "ORDER_DETAIL.GOODS_NO>GOODS.GOODS_NO", "ORDER_DETAIL.GOODS_ATT_NO>GOODS_ATTRIBUTE.GOODS_ATT_NO",
            "REVIEW.GOODS_NO>GOODS.GOODS_NO", "GOODS_QNA.GOODS_NO>GOODS.GOODS_NO",
            "BASKET.GOODS_NO>GOODS.GOODS_NO", "BASKET.GOODS_ATT_NO>GOODS_ATTRIBUTE.GOODS_ATT_NO",
            "GOODS_LIKE.GOODS_NO>GOODS.GOODS_NO"));
        if (tables.contains("REVIEW_IMAGE")) known.add("REVIEW_IMAGE.GOODS_NO>GOODS.GOODS_NO");
        if (tables.contains("CLAIM_HISTORY")) {
            known.add("CLAIM_HISTORY.IN_ATT_NO>GOODS_ATTRIBUTE.GOODS_ATT_NO");
            known.add("CLAIM_HISTORY.OUT_ATT_NO>GOODS_ATTRIBUTE.GOODS_ATT_NO");
        }
        // Inspect existing rules only. No requirement that any or all FK edges exist.
        for (Map<String,Object> constraint:constraints) {
            String edge=value(constraint,"CHILD_TABLE")+"."+value(constraint,"CHILD_COLUMN")+">"+value(constraint,"PARENT_TABLE")+"."+value(constraint,"PARENT_COLUMN");
            if (!known.contains(edge) || !"1".equals(value(constraint,"LOCAL_RELATION"))
                    || !"1".equals(value(constraint,"CHILD_COLUMNS")) || !"1".equals(value(constraint,"PARENT_COLUMNS")))
                return "추가 참조 관계가 확인되어 삭제를 차단했습니다. 관리자 연동 계약 확인이 필요합니다.";
            boolean managedChild="GOODS_ATTRIBUTE.GOODS_NO>GOODS.GOODS_NO".equals(edge)
                || "GOODS_IMAGE.GOODS_NO>GOODS.GOODS_NO".equals(edge);
            // These two child tables are explicitly removed in this same transaction.
            if (!managedChild && "ENABLED".equals(value(constraint,"STATUS")) && !"NO ACTION".equals(value(constraint,"DELETE_RULE")))
                return "연결 기록을 함께 변경하는 DB 규칙이 있어 삭제를 중단했습니다. 관련 기록을 먼저 확인해 주세요.";
        }
        return null;
    }

    private static final class DeleteConflict extends RuntimeException {
        private static final long serialVersionUID=1L;
    }
}
