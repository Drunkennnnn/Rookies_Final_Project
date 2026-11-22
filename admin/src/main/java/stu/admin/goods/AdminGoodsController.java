package stu.admin.goods;
import static stu.admin.form.AdminFormValues.*;
import java.util.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import stu.common.common.CommandMap;
import stu.common.login.LoginRequired;
import stu.common.image.ProductImageService;
import stu.common.image.ProductImageServlet;

@LoginRequired(LoginRequired.Identity.ADMIN)
@Controller
public class AdminGoodsController {
    @Resource(name="adminGoodsDao") private AdminGoodsDao dao;
    @Resource(name="productImageService") private ProductImageService images;
    @Resource(name="adminGoodsService") private AdminGoodsService service;
    @Resource(name="adminGoodsDeletionService") private AdminGoodsDeletionService deletion;
    @RequestMapping(value="/adminGoodsList.do",method=RequestMethod.GET)
    public ModelAndView goodsList(CommandMap p,HttpServletRequest request) {
        int page=1;
        try { page=Math.max(1,Math.min(1000000,Integer.parseInt(request.getParameter("page")))); }
        catch (NumberFormatException ignored) { }
        p.put("keyword",request.getParameter("keyword"));
        int total=dao.count(p.getMap());
        int pages=(int)Math.max(1L,(total+19L)/20L);
        page=Math.min(page,pages);
        p.put("start",(page-1)*20+1); p.put("end",page*20);
        List<Map<String,Object>> rows=dao.list(p.getMap());
        ModelAndView view=new ModelAndView("admin/goods_list");
        view.addObject("goodsList",rows); view.addObject("page",page);
        view.addObject("total",total); view.addObject("pages",pages);
        view.addObject("hasNext",page<pages);
        view.addObject("keyword",request.getParameter("keyword")); return view;
    }
    @RequestMapping(value={"/shop/openGoodsWrite.do","/adminGoodsWriteForm.do"})
    public ModelAndView goodsWriteForm() { return form(new HashMap<String,Object>(),false,null); }
    @RequestMapping(value="/shop/goodsModifyForm.do")
    public ModelAndView goodsModifyForm(CommandMap p,RedirectAttributes redirect) {
        if (!id(p.get("IDX"))) return list(redirect,"상품 번호를 확인해 주세요.");
        Map<String,Object> goods=dao.edit(p.getMap());
        if (goods==null) return list(redirect,"상품이 없거나 삭제되었습니다.");
        goods.put("IDX",goods.get("GOODS_NO")); goods.put("GOODS_CONTENT",text(goods.get("GOODS_CONTENT")));
        return form(goods,true,null);
    }
    @RequestMapping(value="/shop/goodsWrite.do",method=RequestMethod.POST)
    public ModelAndView goodsWrite(CommandMap p,RedirectAttributes redirect,HttpServletRequest request) { return save(p.getMap(),false,redirect,request); }
    @RequestMapping(value="/adminGoodsUpdate.do",method=RequestMethod.POST)
    public ModelAndView goodsUpdate(CommandMap p,RedirectAttributes redirect,HttpServletRequest request) { return save(p.getMap(),true,redirect,request); }
    private ModelAndView save(Map<String,Object> input,boolean modify,RedirectAttributes redirect,
            HttpServletRequest request) {
        Map<String,String> errors=service.validate(input,modify);
        if (!errors.isEmpty()) return form(input,modify,errors);
        Set<String> existing = new HashSet<String>();
        if (modify) {
            Map<String,Object> old = dao.edit(input);
            if (old == null) { errors.put("form","상품이 없거나 삭제되었습니다."); return form(input,true,errors); }
            existing.addAll(service.imageNames(old.get("GOODS_CONTENT")));
        }
        boolean missingLegacy = false;
        for (String name : service.imageNames(input.get("GOODS_CONTENT"))) {
            boolean present = images.exists(name);
            if (!present) try {
                present = ProductImageServlet.localResource(request.getSession().getServletContext(),name) != null;
            } catch (java.io.IOException error) {
                throw new IllegalStateException("기존 이미지 저장소를 확인하지 못했습니다.",error);
            }
            if (!present && existing.contains(name) && !name.startsWith("blob-")) {
                // Another EC2 may hold this old file. Preserve it without claiming it exists.
                missingLegacy = true;
            } else if (!present) {
                errors.put("GOODS_CONTENT","본문 이미지 원본을 찾을 수 없습니다. 이미지를 다시 업로드해 주세요.");
            }
        }
        if (!errors.isEmpty()) return form(input,modify,errors);
        try { service.save(input,modify); }
        catch (IllegalArgumentException ex) { errors.put("form",ex.getMessage()); return form(input,modify,errors); }
        String message = modify?"상품을 수정했습니다.":"상품을 등록했습니다.";
        if (missingLegacy) message += " 기존 이미지 중 관리자 서버에 없는 파일이 있습니다. 쇼핑몰 서버 확인 또는 BLOB 이전이 필요합니다.";
        return list(redirect,message);
    }
    @RequestMapping(value={"/shop/goodsDelete.do","/adminGoodsExclude.do"},method=RequestMethod.POST)
    public ModelAndView exclude(CommandMap p,RedirectAttributes redirect) { return list(redirect,service.exclude(text(p.get("IDX")))); }
    @stu.admin.login.AdminDeletePasswordRequired
    @stu.admin.csrf.AdminCsrfProtected
    @RequestMapping(value="/adminGoodsDelete.do",method=RequestMethod.POST)
    public ModelAndView delete(CommandMap p,RedirectAttributes redirect) {
        String message=deletion.delete(text(p.get("IDX")));
        redirect.addFlashAttribute("message",message);
        redirect.addAttribute("keyword",value(p.getMap(),"keyword"));
        String page=value(p.getMap(),"page");
        redirect.addAttribute("page",page.matches("[1-9][0-9]{0,5}")?page:"1");
        return new ModelAndView("redirect:/adminGoodsList.do");
    }
    @RequestMapping(value="/adminGoodsQnaAnswer.do",method=RequestMethod.POST)
    public ModelAndView answer(CommandMap p,RedirectAttributes redirect) {
        Map<String,Object> input=p.getMap(); String product=service.questionProduct(input);
        if (!id(product)) return list(redirect,"상품 문의가 없거나 번호가 올바르지 않습니다.");
        Map<String,Object> lookup=new HashMap<String,Object>(); lookup.put("IDX",product);
        Map<String,Object> goods=dao.edit(lookup);
        if (goods==null) return list(redirect,"문의에 연결된 상품이 없습니다.");
        if (!html(input.get("GOODS_QNA_AN"))) {
            goods.put("IDX",product); goods.put("GOODS_CONTENT",text(goods.get("GOODS_CONTENT")));
            Map<String,String> errors=errors(); errors.put("GOODS_QNA_AN","답변 내용을 입력해 주세요.");
            ModelAndView view=form(goods,true,errors); view.addObject("answerForm",input); return view;
        }
        redirect.addFlashAttribute("message",service.answer(input)?"답변을 저장했습니다.":"문의가 없거나 삭제되었습니다.");
        ModelAndView view=new ModelAndView("redirect:/shop/goodsModifyForm.do"); view.addObject("IDX",product); return view;
    }
    private ModelAndView form(Map<String,Object> input,boolean modify,Map<String,String> errors) {
        List<Map<String,Object>> options=Collections.emptyList();
        Object saleState=null;
        List<Map<String,Object>> questions=Collections.emptyList();
        if (modify && id(input.get("IDX"))) {
            Map<String,Object> current=dao.edit(input);
            saleState=current==null?null:current.get("GUBUN");
            options=dao.options(input); questions=dao.questions(input);
            if (!input.containsKey("GOODS_ATT_SIZE") && !"1".equals(value(input,"CHECKBOX_FIELDS"))) {
                Set<String> sizes=new LinkedHashSet<String>();
                for (Map<String,Object> option:options) sizes.addAll(AdminGoodsSelections.tokens(option.get("GOODS_ATT_SIZE")));
                input.put("GOODS_ATT_SIZE",String.join(",",sizes));
            }
        }
        ModelAndView view=new ModelAndView("admin/goods_form");
        view.addObject("form",redisplay(input,errors)); view.addObject("modify",modify);
        view.addObject("formTitle",modify?"상품 수정":"상품 등록"); view.addObject("errors",errors);
        view.addObject("options",options); view.addObject("saleState",saleState); view.addObject("qnaList",questions);
        view.addObject("pickChoices",AdminGoodsSelections.pickChoices(input.get("GOODS_PICK")));
        view.addObject("selectedPicks",AdminGoodsSelections.selected(input.get("GOODS_PICK"),true));
        view.addObject("sizeChoices",AdminGoodsSelections.sizeChoices(input.get("GOODS_ATT_SIZE"),options));
        view.addObject("selectedSizes",AdminGoodsSelections.selected(input.get("GOODS_ATT_SIZE"),false));
        return view;
    }
    private ModelAndView list(RedirectAttributes redirect,String message) {
        redirect.addFlashAttribute("message",message); return new ModelAndView("redirect:/adminGoodsList.do");
    }
}
