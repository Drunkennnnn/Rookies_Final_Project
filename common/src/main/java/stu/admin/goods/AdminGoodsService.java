package stu.admin.goods;
import static stu.admin.form.AdminFormValues.*;
import java.math.BigDecimal;
import java.net.URI;
import java.util.*;
import java.util.regex.*;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service("adminGoodsService")
public class AdminGoodsService {
    @Resource(name="adminGoodsDao") private AdminGoodsDao dao;
    @Resource(name="orderTransactionTemplate") private TransactionTemplate transaction;
    public Map<String,String> validate(Map<String,Object> form, boolean modify) {
        AdminGoodsSelections.normalize(form);
        Map<String,String> errors=errors();
        required(errors,form,"GOODS_NAME","상품명");
        if (!html(form.get("GOODS_CONTENT"))) errors.put("GOODS_CONTENT","상품 내용을 입력해 주세요.");
        else if (imageNames(form.get("GOODS_CONTENT")).isEmpty()) errors.put("GOODS_CONTENT","상품 목록에 표시할 업로드 이미지를 본문에 1개 이상 추가해 주세요.");
        if (!Arrays.asList("outer","top","one-piece","bottom","acc").contains(value(form,"GOODS_CATEGORY"))) errors.put("GOODS_CATEGORY","카테고리를 선택해 주세요.");
        for (String key:new String[]{"GOODS_ORIGIN_PRICE","GOODS_SALE_PRICE","GOODS_SELL_PRICE"})
            if (!money(form.get(key))) errors.put(key,"원가·할인가·판매가는 0 이상의 숫자로 입력해 주세요.");
        if (modify && !id(form.get("IDX"))) errors.put("IDX","상품 번호를 확인해 주세요.");
        String mode=value(form,"OPTIONS_MODE");
        if (modify && !mode.isEmpty() && !"keep".equals(mode) && !"edit".equals(mode)) errors.put("OPTIONS_MODE","옵션 처리 방식을 확인해 주세요.");
        if (!modify || "edit".equals(mode)) {
            if (tokens(form.get("GOODS_ATT_SIZE")).isEmpty()) errors.put("GOODS_ATT_SIZE","상품 사이즈를 입력해 주세요.");
            if (tokens(form.get("GOODS_ATT_COLOR")).isEmpty()) errors.put("GOODS_ATT_COLOR","상품 색상을 입력해 주세요.");
            if (!value(form,"GOODS_ATT_AMOUNT").matches("[0-9]+")) errors.put("GOODS_ATT_AMOUNT","상품 수량은 0 이상의 정수로 입력해 주세요.");
        }
        return errors;
    }
    public String save(final Map<String,Object> input, final boolean modify) {
        if (!validate(input,modify).isEmpty()) throw new IllegalArgumentException("상품 입력값을 확인해 주세요.");
        return transaction.execute(status -> {
            Map<String,Object> row=new HashMap<String,Object>(input);
            if (modify && dao.lock(row)==null) throw new IllegalArgumentException("상품이 없거나 삭제되었습니다.");
            for (String key:new String[]{"GOODS_ORIGIN_PRICE","GOODS_SALE_PRICE","GOODS_SELL_PRICE"}) row.put(key,new BigDecimal(value(input,key).trim()));
            if (value(row,"GOODS_PICK").trim().isEmpty()) row.put("GOODS_PICK"," ");
            row.put("GOODS_KEYWORD",value(input,"GOODS_KEYWORD"));
            List<String> images=imageNames(row.get("GOODS_CONTENT"));
            row.put("GOODS_THUMBNAIL",images.isEmpty()?"":images.get(0));
            row.put("UPLOAD_SAVE_NAME",String.join(",",images));
            if (modify) {
                if (dao.save(row)!=1) throw new IllegalArgumentException("상품이 없거나 삭제되었습니다.");
            } else {
                dao.create(row);
                row.put("GUBUN","0"); // Listing contract: explicitly establish the initial sale state.
                dao.state(row);
            }
            dao.thumbnail(row);
            dao.replaceImages(row);
            if (!modify || "edit".equals(value(input,"OPTIONS_MODE"))) saveOptions(row);
            return value(row,"IDX");
        });
    }
    private void saveOptions(Map<String,Object> form) {
        List<Map<String,Object>> existing=dao.options(form);
        for (String color:tokens(form.get("GOODS_ATT_COLOR"))) for (String size:tokens(form.get("GOODS_ATT_SIZE"))) {
            Map<String,Object> option=new HashMap<String,Object>(form);
            option.put("GOODS_ATT_COLOR",color); option.put("GOODS_ATT_SIZE",size);
            option.put("GOODS_ATT_AMOUNT",new BigDecimal(value(form,"GOODS_ATT_AMOUNT")));
            boolean found=false;
            for (Map<String,Object> old:existing) if (size.equals(value(old,"GOODS_ATT_SIZE")) && color.equals(value(old,"GOODS_ATT_COLOR"))) {
                option.put("GOODS_ATT_NO",old.get("GOODS_ATT_NO")); dao.stock(option); found=true;
            }
            if (!found) dao.option(option);
        }
        // Preserve historical option IDs and all combinations not explicitly edited.
    }
    public String exclude(final String number) {
        if (!id(number)) return "상품 번호를 확인해 주세요.";
        return transaction.execute(status -> {
            Map<String,Object> p=new HashMap<String,Object>(); p.put("IDX",number);
            Map<String,Object> old=dao.lock(p);
            if (old==null) return "존재하지 않는 상품입니다.";
            if (!"0".equals(value(old,"GUBUN"))) return "이미 판매 제외된 상품입니다.";
            p.put("GUBUN","1");
            return dao.state(p)==1?"상품을 판매 목록에서 제외했습니다.":"상품 상태가 변경되지 않았습니다.";
        });
    }
    public String questionProduct(Map<String,Object> form) { return id(form.get("GOODS_QNA_NO"))?text(dao.questionProduct(form)):""; }
    public boolean answer(final Map<String,Object> form) { return transaction.execute(status -> dao.answer(form)==1); }
    private Set<String> tokens(Object value) {
        Set<String> result=new LinkedHashSet<String>();
        for (String item:text(value).split(",")) if (!item.trim().isEmpty()) result.add(item.trim());
        return result;
    }
    private List<String> imageNames(Object content) {
        Set<String> names=new LinkedHashSet<String>();
        Matcher images=Pattern.compile("<img\\b[^>]*?\\bsrc\\s*=\\s*([\"'])(.*?)\\1",Pattern.CASE_INSENSITIVE|Pattern.DOTALL).matcher(text(content));
        while (images.find()) try {
            String path=URI.create(images.group(2).replace("&amp;","&")).getPath();
            int start=path==null?-1:path.indexOf("/file/");
            if (start>=0 && start+6<path.length()) names.add(path.substring(start+6));
        } catch (IllegalArgumentException ignored) { /* Unrecognized image URL; retain original content. */ }
        return new ArrayList<String>(names);
    }
}
