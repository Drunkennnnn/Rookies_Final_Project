package stu.member.my;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Resource;

import org.apache.log4j.Logger;
import org.springframework.stereotype.Service;

import stu.common.common.CommandMap;

@Service("myOrderService")
public class MyOrderServiceImpl implements MyOrderService {
	
Logger log = Logger.getLogger(this.getClass()); // 로그
	
	@Resource(name="myOrderDao")
	private MyOrderDao myOrderDao;
    @Resource(name="claimService") private stu.claims.ClaimService claimService;

    @Resource(name="orderTransactionTemplate")
    private org.springframework.transaction.support.TransactionTemplate transactions;

    private boolean validOrder(CommandMap map) {
        Object no = map.get("order_no");
        if (no != null && stu.admin.main.OrderProcessingService.validOrderNo(no.toString())) return true;
        map.put("processingMessage", "올바른 주문번호를 입력해 주세요.");
        return false;
    }

	@Override
	public List<Map<String, Object>> myOrderList(CommandMap commandMap) throws Exception {
        List<Map<String, Object>> orders = myOrderDao.myOrderList(commandMap);
        if (orders.isEmpty()) return orders;

        // Delivery and claim progress have separate state fields. Read both,
        // without changing the order's delivery state or issuing per-row queries.
        Map<String, List<Map<String, Object>>> claimsByOrder = new HashMap<>();
        for (Map<String, Object> claim : myOrderDao.myAsList(commandMap)) {
            String orderNo = String.valueOf(claim.get("ORDER_NO"));
            claimsByOrder.computeIfAbsent(orderNo, key -> new ArrayList<>()).add(claim);
        }
        for (Map<String, Object> order : orders) {
            String orderNo = String.valueOf(order.get("ORDER_NO"));
            order.put("CLAIM_REQUESTS", claimsByOrder.getOrDefault(orderNo, Collections.emptyList()));
        }
        return orders;
	}

	@Override
	public void order_ok(CommandMap commandMap) throws Exception {
		// TODO Auto-generated method stub
		if (!validOrder(commandMap)) return;
        int rows = myOrderDao.order_ok(commandMap);
        commandMap.put("processingMessage", rows == 1 ? "수취 확인되었습니다." : "이미 처리되었거나 수취 확인할 수 없는 주문입니다.");
		
	}

	@Override
	public void order_state_cancle(final CommandMap commandMap) throws Exception {
        if (!validOrder(commandMap)) return;
        transactions.execute(new org.springframework.transaction.support.TransactionCallbackWithoutResult() {
            @Override protected void doInTransactionWithoutResult(org.springframework.transaction.TransactionStatus status) {
                try {
                    cancelInTransaction(commandMap);
                } catch (Exception ex) {
                    // Checked DAO exceptions must also trigger rollback.
                    throw new IllegalStateException("Order cancellation failed", ex);
                }
            }
        });
    }

    private void cancelInTransaction(CommandMap commandMap) throws Exception {
		
		if (myOrderDao.list_cancle(commandMap) != 1) {
            commandMap.put("processingMessage", "이미 처리되었거나 취소할 수 없는 주문입니다.");
            return;
        }
        commandMap.put("processingMessage", "주문이 취소되었습니다.");  //주문상태 취소로 변경
		myOrderDao.detail_cancle(commandMap); //주문디테일상태 환불로 변경
		
        java.util.Map<String,Object> owner = myOrderDao.claimOrderOwner(commandMap);
        myOrderDao.claimMemberLock(owner);
		List<Map<String, Object>> point = myOrderDao.list_point_search(commandMap); //주문테이블에서 사용포인트 가져옴
		//System.out.println("포인트값"+point); 포인트값[{ORDER_USE_POINT=0, ORDER_SAVE_POINT=3000, MEMBER_NO=2, POINT_TOTAL=25000}]

		int order_no = Integer.parseInt(point.get(0).get("ORDER_NO").toString());
		int member_no = Integer.parseInt(point.get(0).get("MEMBER_NO").toString());
		int use_point = Integer.parseInt(point.get(0).get("ORDER_USE_POINT").toString());
		int save_point = Integer.parseInt(point.get(0).get("ORDER_SAVE_POINT").toString());
		int point_total = Integer.parseInt(point.get(0).get("POINT_TOTAL").toString());
		int use_hap = 0; int save_hap = 0;
		System.out.println(use_point+"/"+save_point+"/"+member_no);

		use_hap = point_total + use_point; // 사용한 포인트는 total_point에 합산
		save_hap = point_total + use_point - save_point; // 적립한 포인트는 total_point에서 차감
		
		commandMap.put("order_no", order_no);
		commandMap.put("member_no", member_no);		
		commandMap.put("order_use_point", use_point);
		commandMap.put("order_save_point", save_point);
		commandMap.put("use_hap", use_hap);
		commandMap.put("save_hap", save_hap);
		
		if( use_point > 0 ) { //주문결제시 사용포인트가 있다면
			myOrderDao.use_point_reset(commandMap);//사용포인트 취소 
			myOrderDao.save_point_reset(commandMap); //적립포인트 취소
		} else {
			myOrderDao.save_point_reset(commandMap); //적립포인트 취소
		}
		 
		
		List<Map<String, Object>> list_stock_search = myOrderDao.list_stock_search(commandMap);	 // 주문디테일에서 상품속성번호, 수량 가져옴
		//System.out.println("주문디테일 상품속성,수량:"+list_stock_search);
				
		int goods_att_no = 0;
		int order_detail_amount = 0;
		
		//주문한 수 만큼 상품개수를 다시 채움
		for (int i=0; i < list_stock_search.size(); i++) {
		goods_att_no = Integer.parseInt(list_stock_search.get(i).get("GOODS_ATT_NO").toString());
		order_detail_amount = Integer.parseInt(list_stock_search.get(i).get("ORDER_DETAIL_AMOUNT").toString());
		commandMap.put("goods_att_no", goods_att_no);		
		commandMap.put("order_detail_amount", order_detail_amount);
		System.out.println("size"+list_stock_search.size()+"******************** 값들 :"+goods_att_no+" / "+order_detail_amount);		
		myOrderDao.list_stock_reset(commandMap);
		}
		/* 가져온값에 size()를 구해 for문을 돌리고 상품속성번호에 상품 수량을 ++ 해줌	 */
		
	}
	
	@Override
	public List<Map<String, Object>> changeForm_a(CommandMap commandMap) throws Exception { //AS폼 데이타A 
		// TODO Auto-generated method stub
		return myOrderDao.changeForm_a(commandMap);
	}
	@Override
	public List<Map<String, Object>> changeForm_b(CommandMap commandMap) throws Exception { //AS폼 데이타B
		// TODO Auto-generated method stub
		return myOrderDao.changeForm_b(commandMap);
	}

	@Override
	public String pwd_chk(CommandMap commandMap) throws Exception { //패스워드 체크
		// TODO Auto-generated method stub
		return myOrderDao.pwd_chk(commandMap);
	}

	@Override
	public void order_change(CommandMap commandMap) throws Exception { //AS요청  처리
		// TODO Auto-generated method stub
		claimService.apply(commandMap.getMap());
	}

	@Override
	public List<Map<String, Object>> myAsList(CommandMap commandMap) throws Exception { //마이페이지 AS요청 LIST 
		// TODO Auto-generated method stub
		return myOrderDao.myAsList(commandMap);
	}

}
