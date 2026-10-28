package stu.shop.order;

import java.util.List;
import java.util.Map;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;

import org.apache.log4j.Logger;
import org.springframework.stereotype.Service;

import stu.common.common.CommandMap;

@Service("orderService")
public class OrderServiceImpl implements OrderService{
Logger log = Logger.getLogger(this.getClass()); // 로그
	
	@Resource(name="orderDao") 
	private OrderDao orderDao;

    @Resource(name="orderTransactionTemplate")
    private org.springframework.transaction.support.TransactionTemplate transactions;

    private static final String TOTAL_UPDATED = OrderServiceImpl.class.getName() + ".totalUpdated";

    // A server-created, request-local receipt preserves the legacy two-call sequence.
    // Request parameters are strings/arrays and cannot be mistaken for this receipt.
    private static final class TotalUpdate {
        private final Object orderNo, memberNo;
        TotalUpdate(CommandMap map) { orderNo = map.get("ORDER_NO"); memberNo = map.get("MEMBER_NO"); }
        boolean matches(CommandMap map) {
            return java.util.Objects.equals(orderNo, map.get("ORDER_NO"))
                && java.util.Objects.equals(memberNo, map.get("MEMBER_NO"));
        }
    }

	//주문페이지에서 필요한 정보 검색
	@Override
	public Map<String, Object> orderMemberInfo(CommandMap commandMap, HttpServletRequest request) throws Exception {
		return (Map<String, Object>) orderDao.orderMemberInfo(commandMap);
	}

	//해당 회원이 보유한 쿠폰 검색
	@Override
	public List<Map<String, Object>> memberCoupon(CommandMap commandMap) throws Exception {
		return (List<Map<String, Object>>) orderDao.memberCoupon(commandMap);
	}

	//주문테이블 입력
	@Override
	public void insertOrder(CommandMap commandMap, HttpServletRequest request) throws Exception {
		commandMap.remove(TOTAL_UPDATED);
		transactions.execute(status -> {
            try {
                orderDao.insertOrder(commandMap);
                orderDao.updateMember(commandMap);
            }
            catch (Exception ex) { throw new IllegalStateException("Order creation failed", ex); }
            return null;
        });
        commandMap.put(TOTAL_UPDATED, new TotalUpdate(commandMap));
	}
	
	//입력한 주문 번호검색(주문완료 페이지에서 주문번호 보여주기)
	@Override public Map<String, Object> selectOrder(CommandMap commandMap, HttpServletRequest request) throws Exception { 
		return (Map<String, Object>) orderDao.selectOrder(commandMap); 
	}

	@Override
	public void orderModify(CommandMap commandMap, HttpServletRequest request) throws Exception {
		orderDao.orderModify(commandMap);
		
	}

	@Override
	public void updateMember(CommandMap commandMap, HttpServletRequest request) throws Exception {
        Object receipt = commandMap.get(TOTAL_UPDATED);
        if (receipt instanceof TotalUpdate && ((TotalUpdate)receipt).matches(commandMap)) return;
		transactions.execute(status -> {
            try {
                orderDao.claimMemberLock(commandMap);
                orderDao.updateMember(commandMap);
            } catch (Exception ex) { throw new IllegalStateException("Member order total update failed", ex); }
            return null;
        });
        commandMap.put(TOTAL_UPDATED, new TotalUpdate(commandMap));
		
	}
	
	
	
	
	  
	 
	
}
