import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.sql.*;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import com.google.gson.*;

/** Lab-only fixtures. Original rows are fingerprinted; cleanup only targets this run. */
public class Step4Database {
    static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    static Connection db;
    static String tag;
    static JsonArray actors;
    static Path directory;
    static String operation = "initialization";

    static void save(String name, Object value) throws Exception {
        Files.write(directory.resolve(name), JSON.toJson(value).getBytes(StandardCharsets.UTF_8));
    }
    static long scalar(String sql, Object... values) throws Exception {
        try (PreparedStatement statement = db.prepareStatement(sql)) {
            statement.setQueryTimeout(10);
            for(int i=0;i<values.length;i++) statement.setObject(i+1,values[i]);
            try(ResultSet result=statement.executeQuery()) { result.next(); return result.getLong(1); }
        }
    }
    static int change(String sql, Object... values) throws Exception {
        try(PreparedStatement statement=db.prepareStatement(sql)) {
            statement.setQueryTimeout(10);
            for(int i=0;i<values.length;i++) statement.setObject(i+1,values[i]);
            return statement.executeUpdate();
        }
    }
    static void insert(String table,Object... pairs) throws Exception {
        operation = "fixture insert into " + table;
        String columns="", parameters="";Object[] values=new Object[pairs.length/2];
        for(int i=0;i<pairs.length;i+=2) {
            if(i>0) { columns+=",";parameters+=","; }
            columns+=pairs[i];parameters+="?";values[i/2]=pairs[i+1];
        }
        change("INSERT INTO "+table+" ("+columns+") VALUES ("+parameters+")",values);
    }
    static String hex(byte[] bytes) {
        StringBuilder out=new StringBuilder();for(byte b:bytes)out.append(String.format("%02x",b&255));return out.toString();
    }
    static JsonObject fingerprint() throws Exception {
        List<String> tables=new ArrayList<String>();
        try(Statement s=db.createStatement();ResultSet r=s.executeQuery("SELECT TABLE_NAME FROM USER_TABLES ORDER BY TABLE_NAME")) {
            while(r.next())tables.add(r.getString(1));
        }
        JsonObject result=new JsonObject();
        for(String table:tables) {
            if(!table.matches("[A-Z][A-Z0-9_]*"))throw new AssertionError("Unexpected table name");
            List<String> rows=new ArrayList<String>();
            try(Statement s=db.createStatement();ResultSet r=s.executeQuery("SELECT * FROM \""+table+"\"")) {
                int columns=r.getMetaData().getColumnCount();
                while(r.next()) {
                    MessageDigest hash=MessageDigest.getInstance("SHA-256");
                    for(int i=1;i<=columns;i++) {
                        String value=r.getString(i);
                        byte[] data=(value==null?"NULL":value.length()+":"+value).getBytes(StandardCharsets.UTF_8);
                        hash.update(data);hash.update((byte)0);
                    }
                    rows.add(hex(hash.digest()));
                }
            }
            Collections.sort(rows);JsonObject rowInfo=new JsonObject();rowInfo.addProperty("count",rows.size());
            rowInfo.addProperty("sha256",hex(MessageDigest.getInstance("SHA-256").digest(rows.toString().getBytes(StandardCharsets.UTF_8))));
            result.add(table,rowInfo);
        }
        return result;
    }
    static void seed() throws Exception {
        if(Files.exists(directory.resolve("fixtures.json")))throw new AssertionError("Existing run; inspect or clean up before another seed");
        save("before.json",fingerprint());
        tag="sep4_"+UUID.randomUUID().toString().replace("-","").substring(0,10);
        int base=1800000000+new Random().nextInt(10000000);actors=new JsonArray();
        int index=0;
        for(String role:Arrays.asList("baseline","web","admin")) {
            int id=base+index++;
            for(String[] key:new String[][]{{"MEMBER","MEMBER_NO"},{"GOODS","GOODS_NO"},{"GOODS_ATTRIBUTE","GOODS_ATT_NO"},{"POINT","POINT_NO"},{"ORDER_LIST","ORDER_NO"},{"ORDER_DETAIL","ORDER_DETAIL_NO"},{"COUPON","COUPON_NO"},{"UPLOAD","UPLOAD_NO"},{"AS_LIST","AS_NO"}})
                if(scalar("SELECT COUNT(*) FROM "+key[0]+" WHERE "+key[1]+"=?",id)!=0)throw new AssertionError("Fixture ID collision");
            String username=tag+"_"+role;String password=UUID.randomUUID().toString();String marker=tag+"_"+role;
            JsonObject actor=new JsonObject();actor.addProperty("role",role);actor.addProperty("id",id);
            actor.addProperty("username",username);actor.addProperty("password",password);actor.addProperty("marker",marker);actors.add(actor);
            insert("MEMBER","MEMBER_NO",id,"MEMBER_ID",username,"MEMBER_PASSWD",password,"MEMBER_NAME","admin","MEMBER_BIRTH",java.sql.Date.valueOf("2000-01-01"),"MEMBER_EMAIL","fixture@example.invalid","MEMBER_PHONE","01000000000","MEMBER_ZIPCODE","12345","MEMBER_ADDR1","fixture","MEMBER_ADDR2","fixture","MEMBER_DATE",new Timestamp(System.currentTimeMillis()),"MEMBER_LOG",new Timestamp(System.currentTimeMillis()),"MEMBER_GRADE","NORMAL","MEMBER_TOTAL",0,"EMAIL_AGREE","0","SMS_AGREE","0","MEMBER_DELETE","0");
            insert("GOODS","GOODS_NO",id,"GOODS_CATEGORY","1","GOODS_NAME",marker+"_product","GOODS_CONTENT","<p>"+marker+"</p>","GOODS_ORIGIN_PRICE",1000,"GOODS_SELL_PRICE",1000,"GOODS_SALE_PRICE",0,"GOODS_DATE",new Timestamp(System.currentTimeMillis()),"GOODS_KEYWORD",marker,"GOODS_READCNT",0,"GOODS_PICK","0","GUBUN","0");
            insert("GOODS_ATTRIBUTE","GOODS_ATT_NO",id,"GOODS_NO",id,"GOODS_ATT_SIZE","M","GOODS_ATT_COLOR","black","GOODS_ATT_AMOUNT",20,"GOODS_ATT_DISPLAY","0");
            insert("POINT","POINT_NO",id,"MEMBER_NO",id,"POINT_VAL",0,"POINT_TOTAL",0,"POINT_SAVE_DATE",new Timestamp(System.currentTimeMillis()));
            insert("COUPON","COUPON_NO",id,"COUPON_ID",marker,"COUPON_VALUE","5","COUPON_S_VALIDITY",java.sql.Date.valueOf("2020-01-01"),"COUPON_E_VALIDITY",java.sql.Date.valueOf("2099-01-01"));
            insert("ORDER_LIST","ORDER_NO",id,"MEMBER_NO",id,"ORDER_NAME","fixture","ORDER_ZIPCODE",12345,"ORDER_ADDR1","fixture","ORDER_ADDR2","fixture","ORDER_PHONE",1000000000,"ORDER_PAY_NAME","fixture","ORDER_PAY_OPTION","fixture","ORDER_PAY_BANK","fixture","ORDER_DATE",new Timestamp(System.currentTimeMillis()),"ORDER_TOTAL_ORDER_PRICE",1000,"ORDER_TOTAL_PAY_PRICE",1000,"ORDER_STATE","0","ORDER_USE_POINT",0,"ORDER_SAVE_POINT",0,"ORDER_FEE",0,"ORDER_EXPRESS","0");
            insert("ORDER_DETAIL","ORDER_DETAIL_NO",id,"ORDER_NO",id,"GOODS_NO",id,"GOODS_ATT_NO",id,"ORDER_DETAIL_PRICE",1000,"ORDER_DETAIL_COLOR","black","ORDER_DETAIL_SIZE","M","ORDER_DETAIL_AMOUNT",1,"COUPON_NO",0,"COUPON_DISCOUNT",0,"ORDER_DISCOUNT_APPLY",0,"ORDER_DETAIL_SAVE_POINT",0,"ORDER_DETAIL_STATE","0");
            insert("AS_LIST","AS_NO",id,"MEMBER_NO",id,"AS_GUBUN","0","AS_TITLE",marker,"AS_CONTENT",marker,"ORDER_NO",id,"ORDER_DETAIL_NO",id,"AS_STATE","0","AS_SDATE",new Timestamp(System.currentTimeMillis()),"AS_EDATE",new Timestamp(System.currentTimeMillis()),"ORDER_STATE","0");
            insert("UPLOAD","UPLOAD_NO",id,"GOODS_NO",id,"UPLOAD_ORIGIN_NAME",marker+".txt","UPLOAD_SAVE_NAME",marker+".txt","UPLOAD_SIZE","20","UPLOAD_DELETE","0");
        }
        JsonObject manifest=new JsonObject();manifest.addProperty("tag",tag);manifest.add("actors",actors);save("fixtures.json",manifest);
        db.commit();System.out.println("SEEDED: three isolated actors; original rows untouched");
    }
    static JsonObject inspect() throws Exception {
        JsonObject result=new JsonObject();
        for(JsonElement item:actors) {
            JsonObject actor=item.getAsJsonObject();int id=actor.get("id").getAsInt();JsonObject counts=new JsonObject();
            for(String table:Arrays.asList("BASKET","GOODS_LIKE","COUPON_STATUS","NOTICE","QNA","GOODS_QNA","REVIEW","ORDER_LIST","POINT"))
                counts.addProperty(table,scalar("SELECT COUNT(*) FROM "+table+" WHERE MEMBER_NO=?",id));
            counts.addProperty("productCount",scalar("SELECT COUNT(*) FROM GOODS WHERE GOODS_NAME LIKE ?",actor.get("marker").getAsString()+"%"));
            counts.addProperty("seedPrice",scalar("SELECT GOODS_SELL_PRICE FROM GOODS WHERE GOODS_NO=?",id));
            counts.addProperty("seedOrderState",scalar("SELECT NVL(MAX(TO_NUMBER(ORDER_STATE)),0) FROM ORDER_LIST WHERE ORDER_NO=?",id));
            counts.addProperty("asState",scalar("SELECT NVL(MAX(TO_NUMBER(AS_STATE)),0) FROM AS_LIST WHERE AS_NO=?",id));
            counts.addProperty("stock",scalar("SELECT GOODS_ATT_AMOUNT FROM GOODS_ATTRIBUTE WHERE GOODS_ATT_NO=?",id));
            counts.addProperty("latestOrderNo",scalar("SELECT NVL(MAX(ORDER_NO),0) FROM ORDER_LIST WHERE MEMBER_NO=?",id));
            counts.addProperty("latestOrderState",scalar("SELECT NVL(MAX(TO_NUMBER(ORDER_STATE)),0) FROM ORDER_LIST WHERE MEMBER_NO=?",id));
            counts.addProperty("newGoodsId",scalar("SELECT NVL(MAX(GOODS_NO),0) FROM GOODS WHERE GOODS_NAME LIKE ?",actor.get("marker").getAsString()+"_created%"));
            counts.addProperty("basketId",scalar("SELECT NVL(MAX(BASKET_NO),0) FROM BASKET WHERE MEMBER_NO=?",id));
            result.add(actor.get("role").getAsString(),counts);
        }
        return result;
    }
    static void cleanup() throws Exception {
        Map<String,Integer> removed=new TreeMap<String,Integer>();
        for(JsonElement item:actors) {
            JsonObject actor=item.getAsJsonObject();int id=actor.get("id").getAsInt();String marker=actor.get("marker").getAsString();
            String ownedGoods="SELECT GOODS_NO FROM GOODS WHERE GOODS_NAME LIKE '"+marker+"%'";
            String ownedReviews="SELECT REVIEW_NO FROM REVIEW WHERE MEMBER_NO="+id;
            for(String table:Arrays.asList("AS_LIST","COUPON_STATUS","BASKET","GOODS_LIKE","GOODS_QNA","QNA","NOTICE","POINT")) {
                int count=change("DELETE FROM "+table+" WHERE MEMBER_NO=?",id);removed.put(table,removed.containsKey(table)?removed.get(table)+count:count);
            }
            removed.put("REVIEW_IMAGE",(removed.containsKey("REVIEW_IMAGE")?removed.get("REVIEW_IMAGE"):0)+change("DELETE FROM REVIEW_IMAGE WHERE GOODS_NO IN ("+ownedGoods+")"));
            change("DELETE FROM UPLOAD WHERE UPLOAD_NO=? OR GOODS_NO IN ("+ownedGoods+") OR REVIEW_NO IN ("+ownedReviews+")",id);
            change("DELETE FROM REVIEW WHERE MEMBER_NO=?",id);
            change("DELETE FROM ORDER_DETAIL WHERE ORDER_NO IN (SELECT ORDER_NO FROM ORDER_LIST WHERE MEMBER_NO=?)",id);
            change("DELETE FROM ORDER_LIST WHERE MEMBER_NO=?",id);
            change("DELETE FROM GOODS_IMAGE WHERE GOODS_NO IN ("+ownedGoods+")");
            change("DELETE FROM GOODS_ATTRIBUTE WHERE GOODS_NO IN ("+ownedGoods+")");
            change("DELETE FROM GOODS WHERE GOODS_NAME LIKE ?",marker+"%");
            change("DELETE FROM COUPON WHERE COUPON_NO=? OR COUPON_ID LIKE ?",id,marker+"%");
            change("DELETE FROM MEMBER WHERE MEMBER_NO=? AND MEMBER_ID=?",id,actor.get("username").getAsString());
        }
        db.commit();JsonObject after=fingerprint();save("after.json",after);
        JsonObject before=JSON.fromJson(new String(Files.readAllBytes(directory.resolve("before.json")),StandardCharsets.UTF_8),JsonObject.class);
        boolean equal=before.equals(after);JsonObject report=new JsonObject();report.addProperty("originalRowsUnchanged",equal);report.add("cleanupCounts",JSON.toJsonTree(removed));save("cleanup-result.json",report);
        if(!equal)throw new AssertionError("Original data fingerprint mismatch: inspect local counts/hashes before any further changes");
        System.out.println("CLEANUP PASS: all original table row counts and hashes restored");
    }
    public static void main(String[] args) throws Exception {
        directory=Paths.get(args[2]);Files.createDirectories(directory);
        NodeList properties=DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File(args[1])).getElementsByTagName("property");
        Properties credentials=new Properties();String url=null;
        for(int i=0;i<properties.getLength();i++) { Element property=(Element)properties.item(i);String name=property.getAttribute("name"),value=property.getAttribute("value");
            if(name.equals("url"))url=value;if(name.equals("username"))credentials.setProperty("user",value);if(name.equals("password"))credentials.setProperty("password",value); }
        credentials.setProperty("oracle.net.CONNECT_TIMEOUT","4000");credentials.setProperty("oracle.jdbc.ReadTimeout","15000");
        if(!args[0].equals("inspect") && !args[0].equals("audit") && (args.length<4||!args[3].equals("--lab-confirmed")))throw new AssertionError("Explicit lab-only execution required");
        try(Connection connection=DriverManager.getConnection(url,credentials)) {
            db=connection;db.setAutoCommit(false);
            if(!args[0].equals("seed")) { JsonObject manifest=JSON.fromJson(new String(Files.readAllBytes(directory.resolve("fixtures.json")),StandardCharsets.UTF_8),JsonObject.class);tag=manifest.get("tag").getAsString();actors=manifest.getAsJsonArray("actors"); }
            if(args[0].equals("seed"))seed();
            else if(args[0].equals("inspect")) { try(Statement statement=db.createStatement()){statement.execute("SET TRANSACTION READ ONLY");} System.out.println(JSON.toJson(inspect()));db.rollback(); }
            else if(args[0].equals("cleanup"))cleanup();
            else if(args[0].equals("audit")) {
                try(Statement statement=db.createStatement()){statement.execute("SET TRANSACTION READ ONLY");}
                long remaining=0;
                for(JsonElement item:actors) {
                    JsonObject actor=item.getAsJsonObject();int id=actor.get("id").getAsInt();String marker=actor.get("marker").getAsString();
                    for(String table:Arrays.asList("MEMBER","BASKET","GOODS_LIKE","COUPON_STATUS","NOTICE","QNA","GOODS_QNA","REVIEW","ORDER_LIST","POINT","AS_LIST"))
                        remaining+=scalar("SELECT COUNT(*) FROM "+table+" WHERE MEMBER_NO=?",id);
                    remaining+=scalar("SELECT COUNT(*) FROM GOODS WHERE GOODS_NAME LIKE ?",marker+"%");
                    remaining+=scalar("SELECT COUNT(*) FROM COUPON WHERE COUPON_ID LIKE ?",marker+"%");
                    remaining+=scalar("SELECT COUNT(*) FROM UPLOAD WHERE UPLOAD_NO=?",id);
                }
                JsonObject audit=new JsonObject();audit.addProperty("fixtureRowsRemaining",remaining);save("fixture-audit.json",audit);db.rollback();
                if(remaining!=0)throw new AssertionError("Fixture residue found");
                System.out.println("PASS: no fixture-owned rows remain (read-only audit)");
            }
            else if(args[0].equals("enrich")) {
                for(JsonElement item:actors) {
                    JsonObject actor=item.getAsJsonObject();int id=actor.get("id").getAsInt();String marker=actor.get("marker").getAsString();
                    if(scalar("SELECT COUNT(*) FROM GOODS WHERE GOODS_NO=? AND GOODS_NAME=?",id,marker+"_product")!=1)throw new AssertionError("Fixture owner mismatch");
                    if(scalar("SELECT COUNT(*) FROM GOODS_IMAGE WHERE GOODS_IMAGE_NUM=?",id)!=0)throw new AssertionError("Fixture image ID collision");
                    insert("GOODS_IMAGE","GOODS_IMAGE_NUM",id,"GOODS_NO",id,"GOODS_IMAGE_ORG",marker+".png","GOODS_IMAGE_STD",marker+".png");
                }
                db.commit();System.out.println("ENRICHED: image metadata only for the three owned fixture products");
            }
            else if(args[0].equals("prepare-checkout")) {
                for(JsonElement item:actors) {
                    int id=item.getAsJsonObject().get("id").getAsInt();
                    change("DELETE FROM AS_LIST WHERE AS_NO=? AND MEMBER_NO=?",id,id);
                    change("DELETE FROM ORDER_DETAIL WHERE ORDER_NO=? AND GOODS_NO=?",id,id);
                    change("DELETE FROM ORDER_LIST WHERE ORDER_NO=? AND MEMBER_NO=?",id,id);
                }
                db.commit();System.out.println("Prepared checkout: removed only the three seeded comparison orders and their owned AS/detail fixtures");
            }
            else throw new AssertionError("Unknown command");
        } catch(SQLException error) {
            System.out.println("SQL_ERROR_CODE="+error.getErrorCode()+" OPERATION="+operation);
            java.util.regex.Matcher identifiers=java.util.regex.Pattern.compile("\"([A-Z][A-Z0-9_]*)\"").matcher(error.getMessage());
            String last=null;while(identifiers.find())last=identifiers.group(1);
            if(last!=null)System.out.println("LAST_SCHEMA_IDENTIFIER="+last);
            System.exit(2);
        }
    }
}
