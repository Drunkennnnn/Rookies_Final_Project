import java.io.File;
import java.lang.reflect.Field;
import java.sql.*;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import stu.claims.*;

/** Real Oracle + real ClaimService/mapper checks. All fixture rows roll back.
 * Sequences can advance. No HTTP, payment, mail, OAuth or diagnostic payloads.
 * Args: datasource.xml Claims_SQL.xml --rollback-only-approved */
public class VerifyClaimsOracleRollback {
    static Connection db;
    static long base=1900000000L+new Random().nextInt(1000000);
    static void inject(Object target,Class<?> owner,String name,Object value) throws Exception {
        Field f=owner.getDeclaredField(name);f.setAccessible(true);f.set(target,value);
    }
    static Map<String,Object> row(Object... pairs) {
        Map<String,Object> result=new HashMap<String,Object>();
        for(int i=0;i<pairs.length;i+=2) result.put(pairs[i].toString(),pairs[i+1]);return result;
    }
    static long value(String sql,long id) throws SQLException {
        try(PreparedStatement s=db.prepareStatement(sql)) {s.setLong(1,id);
            try(ResultSet r=s.executeQuery()) {if(!r.next()) throw new AssertionError("Missing fixture row");return r.getLong(1);}
        }
    }
    static void insert(String table,Object... pairs) throws SQLException {
        StringJoiner columns=new StringJoiner(","),binds=new StringJoiner(",");
        for(int i=0;i<pairs.length;i+=2) {columns.add(pairs[i].toString());binds.add("?");}
        try(PreparedStatement s=db.prepareStatement("INSERT INTO "+table+" ("+columns+") VALUES ("+binds+")")) {
            for(int i=0;i<pairs.length;i+=2) s.setObject(i/2+1,pairs[i+1]);
            if(s.executeUpdate()!=1) throw new AssertionError("Fixture insert failed");
        }
    }
    static void require(boolean yes,String message) {if(!yes) throw new AssertionError(message);}
    static void seed(int type) throws SQLException {
        for(String[] key:new String[][]{{"MEMBER","MEMBER_NO"},{"GOODS","GOODS_NO"},{"ORDER_LIST","ORDER_NO"},{"ORDER_DETAIL","ORDER_DETAIL_NO"},{"AS_LIST","AS_NO"},{"GOODS_ATTRIBUTE","GOODS_ATT_NO"}})
            require(value("SELECT COUNT(*) FROM "+key[0]+" WHERE "+key[1]+" BETWEEN ? AND "+(base+10),base)==0,"Fixture ID collision");
        insert("MEMBER","MEMBER_NO",base,"MEMBER_ID","rollback_"+base,"MEMBER_PASSWD","rollback-only","MEMBER_NAME","rollback-only",
            "MEMBER_BIRTH",java.sql.Date.valueOf("2000-01-01"),"MEMBER_EMAIL","rollback@example.invalid","MEMBER_PHONE","01000000000",
            "MEMBER_ZIPCODE","12345","MEMBER_ADDR1","rollback","MEMBER_ADDR2","rollback","MEMBER_DATE",new Timestamp(System.currentTimeMillis()),
            "MEMBER_LOG",new Timestamp(System.currentTimeMillis()),"MEMBER_GRADE","NORMAL","MEMBER_TOTAL",3000,"EMAIL_AGREE","0","SMS_AGREE","0","MEMBER_DELETE","0");
        insert("GOODS","GOODS_NO",base+1,"GOODS_CATEGORY","top","GOODS_NAME","rollback-only","GOODS_CONTENT","rollback-only",
            "GOODS_ORIGIN_PRICE",1000,"GOODS_SELL_PRICE",1000,"GOODS_SALE_PRICE",0,"GOODS_DATE",new Timestamp(System.currentTimeMillis()),
            "GOODS_KEYWORD","rollback-only","GOODS_READCNT",0,"GOODS_PICK","0","GUBUN","0");
        for(int i=4;i<=5;i++) insert("GOODS_ATTRIBUTE","GOODS_ATT_NO",base+i,"GOODS_NO",base+1,"GOODS_ATT_SIZE","M",
            "GOODS_ATT_COLOR",i==4?"black":"white","GOODS_ATT_AMOUNT",i==4?10:5,"GOODS_ATT_DISPLAY","0");
        insert("ORDER_LIST","ORDER_NO",base+2,"MEMBER_NO",base,"ORDER_NAME","rollback-only","ORDER_ZIPCODE",12345,
            "ORDER_ADDR1","rollback","ORDER_ADDR2","rollback","ORDER_PHONE",1000000000,"ORDER_PAY_NAME","rollback","ORDER_PAY_OPTION","bank",
            "ORDER_PAY_BANK","rollback","ORDER_DATE",new Timestamp(System.currentTimeMillis()),"ORDER_TOTAL_ORDER_PRICE",3000,
            "ORDER_TOTAL_PAY_PRICE",3000,"ORDER_STATE","4","ORDER_USE_POINT",0,"ORDER_SAVE_POINT",0,"ORDER_FEE",0,"ORDER_EXPRESS","0","CLAIM_AWARD_STATE","PENDING");
        insert("ORDER_DETAIL","ORDER_DETAIL_NO",base+3,"ORDER_NO",base+2,"GOODS_NO",base+1,"GOODS_ATT_NO",base+4,
            "ORDER_DETAIL_PRICE",3000,"ORDER_DETAIL_COLOR","black","ORDER_DETAIL_SIZE","M","ORDER_DETAIL_AMOUNT",3,
            "COUPON_NO",0,"COUPON_DISCOUNT",0,"ORDER_DISCOUNT_APPLY",3000,"ORDER_DETAIL_SAVE_POINT",0,"ORDER_DETAIL_STATE","0");
        insert("AS_LIST","AS_NO",base+6,"MEMBER_NO",base,"AS_GUBUN",type,"AS_TITLE","rollback-only","AS_CONTENT","rollback-only",
            "ORDER_NO",base+2,"ORDER_DETAIL_NO",base+3,"AS_STATE","1","AS_SDATE",new Timestamp(System.currentTimeMillis()),
            "AS_EDATE",new Timestamp(System.currentTimeMillis()),"ORDER_STATE","4","AS_REQUEST_QTY",2);
    }
    public static void main(String[] args) throws Exception {
        if(args.length!=3 || !args[2].equals("--rollback-only-approved")) throw new IllegalArgumentException("Explicit rollback-only flag required");
        Properties p=new Properties();String url=null;
        NodeList nodes=DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File(args[0])).getElementsByTagName("property");
        for(int i=0;i<nodes.getLength();i++) {
            Element n=(Element)nodes.item(i);String k=n.getAttribute("name"),v=n.getAttribute("value");
            if(k.equals("url")) url=v;if(k.equals("username")) p.setProperty("user",v);if(k.equals("password")) p.setProperty("password",v);
        }
        p.setProperty("oracle.net.CONNECT_TIMEOUT","5000");p.setProperty("oracle.jdbc.ReadTimeout","15000");
        try(Connection connection=DriverManager.getConnection(url,p)) {
            db=connection;SingleConnectionDataSource source=new SingleConnectionDataSource(connection,true);
            TransactionTemplate tx=new TransactionTemplate(new DataSourceTransactionManager(source));
            SqlSessionFactoryBean factory=new SqlSessionFactoryBean();factory.setDataSource(source);
            factory.setMapperLocations(new org.springframework.core.io.Resource[]{new FileSystemResource(args[1])});factory.afterPropertiesSet();
            ClaimDao dao=new ClaimDao();inject(dao,stu.common.dao.AbstractDao.class,"sqlSession",new SqlSessionTemplate(factory.getObject()));
            ClaimService service=new ClaimService();inject(service,ClaimService.class,"dao",dao);inject(service,ClaimService.class,"transactions",tx);
            for(int type=1;type<=3;type++) {
                final int kind=type;
                tx.execute(status->{
                    try {
                        seed(kind);service.process(row("as_no",base+6,"process_key","confirm"),"CONFIRM",null);
                        Map<String,Object> request=row("as_no",base+6,"process_key","part-one","process_qty",1,"resell_qty",1,"expected_processed",0);
                        if(kind==1) request.put("new_goods_att_no",base+5);
                        String action=kind==1?"EXCHANGE":kind==2?"REFUND":"AS";
                        require(((Number)service.preview(request).get("QTY")).longValue()==1,"Preview quantity differs");
                        service.process(request,action,null);
                        require(value("SELECT AS_PROCESSED_QTY FROM AS_LIST WHERE AS_NO=?",base+6)==1,"Partial quantity differs");
                        service.process(request,action,null);
                        require(value("SELECT COUNT(*) FROM CLAIM_HISTORY WHERE AS_NO=?",base+6)==2,"Replay duplicated history");
                        request.put("process_key","part-two");request.put("expected_processed",1);service.process(request,action,null);
                        require(value("SELECT AS_STATE FROM AS_LIST WHERE AS_NO=?",base+6)==3,"Completion state differs");
                        require(value("SELECT AS_PROCESSED_QTY FROM AS_LIST WHERE AS_NO=?",base+6)==2,"Completed quantity differs");
                        require(value("SELECT COUNT(*) FROM CLAIM_HISTORY WHERE AS_NO=?",base+6)==3,"History count differs");
                        require(value("SELECT ORDER_TOTAL_PAY_PRICE FROM ORDER_LIST WHERE ORDER_NO=?",base+2)==(kind==2?1000:3000),"Order amount differs");
                        require(value("SELECT GOODS_ATT_AMOUNT FROM GOODS_ATTRIBUTE WHERE GOODS_ATT_NO=?",base+4)==(kind==3?10:12),"Return stock differs");
                        require(value("SELECT GOODS_ATT_AMOUNT FROM GOODS_ATTRIBUTE WHERE GOODS_ATT_NO=?",base+5)==(kind==1?3:5),"Dispatch stock differs");
                        require(service.history(row("order_no",base+2)).size()==3,"History read differs");
                        require(!service.lines(row("order_no",base+2)).isEmpty(),"Line status read failed");
                        System.out.println("PASS: Oracle "+action+" confirm, preview, partial/completion, replay, money, stock, history");
                        return null;
                    } catch(SQLException error) {throw new IllegalStateException("Fixture SQL code="+error.getErrorCode());}
                    finally {status.setRollbackOnly();}
                });
                require(value("SELECT COUNT(*) FROM MEMBER WHERE MEMBER_NO=?",base)==0,"Member fixture did not roll back");
                require(value("SELECT COUNT(*) FROM CLAIM_HISTORY WHERE AS_NO=?",base+6)==0,"History fixture did not roll back");
            }
            System.out.println("PASS: all Oracle fixture rows rolled back; sequences may advance");
        }
    }
}
