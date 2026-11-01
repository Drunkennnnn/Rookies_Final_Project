package stu.admin.goods;

import static stu.admin.form.AdminFormValues.*;
import java.util.*;

/** Administrator checkbox transport; customer parameters and stored CSV stay unchanged. */
public final class AdminGoodsSelections {
    private AdminGoodsSelections() { }

    public static Set<String> tokens(Object input) {
        Set<String> values = new LinkedHashSet<String>();
        Object[] parts = input instanceof String[] ? (String[]) input : new Object[]{input};
        for (Object part : parts) for (String item : text(part).split(","))
            if (!item.trim().isEmpty()) values.add(item.trim());
        return values;
    }

    private static Set<String> pickTokens(Object input) {
        Set<String> values=new LinkedHashSet<String>();
        if (input==null) return values;
        Object[] parts=input instanceof String[]?(String[])input:new Object[]{input};
        for (Object part:parts) for (String item:text(part).split(",",-1))
            values.add(item.trim().isEmpty()?" ":item.trim());
        return values;
    }

    public static void normalize(Map<String,Object> input) {
        if (!"1".equals(value(input,"CHECKBOX_FIELDS"))) {
            if (input.get("GOODS_PICK") instanceof String[])
                input.put("GOODS_PICK",String.join(",",pickTokens(input.get("GOODS_PICK"))));
            if (input.get("GOODS_ATT_SIZE") instanceof String[])
                input.put("GOODS_ATT_SIZE",String.join(",",tokens(input.get("GOODS_ATT_SIZE"))));
            return;
        }
        String picks = String.join(",",pickTokens(input.get("PICK")));
        input.put("GOODS_PICK",picks.isEmpty() ? " " : picks);
        input.put("GOODS_ATT_SIZE",String.join(",",tokens(input.get("SIZE"))));
    }

    public static Map<String,Boolean> selected(Object input,boolean blankChoice) {
        Map<String,Boolean> selected = new LinkedHashMap<String,Boolean>();
        for (String value : (blankChoice ? pickTokens(input) : tokens(input))) selected.put(value,true);
        if (blankChoice && selected.isEmpty()) selected.put(" ",true);
        return selected;
    }

    public static Set<String> sizeChoices(Object input,List<Map<String,Object>> options) {
        Set<String> values = new LinkedHashSet<String>(Arrays.asList("FREE","S","M","L","XL"));
        for (Map<String,Object> option : options) values.addAll(tokens(option.get("GOODS_ATT_SIZE")));
        values.addAll(tokens(input));
        return values;
    }

    public static Set<String> pickChoices(Object input) {
        Set<String> values = new LinkedHashSet<String>(Arrays.asList(" ","BEST","MD PICK","MUSTHAVE"));
        values.addAll(pickTokens(input));
        return values;
    }
}
