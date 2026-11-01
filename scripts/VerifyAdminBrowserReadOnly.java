import java.io.*;
import java.sql.*;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.*;

/** Executes only SELECTs in an Oracle read-only transaction; never prints account or row data.
 * Args: local datasource XML, admin mapper XML, optional SELECT-only preflight SQL.
 * Requires MyBatis and Oracle JDBC jars. */
public class VerifyAdminBrowserReadOnly {
    public static void main(String[] args) throws Exception {
        NodeList nodes=DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(new File(args[0])).getElementsByTagName("property");
        Properties properties=new Properties(); String url=null;
        for(int i=0;i<nodes.getLength();i++) {
            Element node=(Element)nodes.item(i);
            String key=node.getAttribute("name"), value=node.getAttribute("value");
            if("url".equals(key)) url=value;
            if("username".equals(key)) properties.setProperty("user",value);
            if("password".equals(key)) properties.setProperty("password",value);
        }
        properties.setProperty("oracle.net.CONNECT_TIMEOUT","4000");
        properties.setProperty("oracle.jdbc.ReadTimeout","5000");
        Configuration configuration=new Configuration();
        configuration.setDefaultStatementTimeout(5);
        try(InputStream mapper=new FileInputStream(args[1])) {
            new XMLMapperBuilder(mapper,configuration,args[1],configuration.getSqlFragments()).parse();
        }
        try(Connection connection=DriverManager.getConnection(url,properties)) {
            connection.setAutoCommit(false);
            try(Statement statement=connection.createStatement()) { statement.execute("SET TRANSACTION READ ONLY"); }
            if(args.length>2) {
                String text=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(args[2])),"UTF-8")
                    .replaceAll("(?m)--[^\\r\\n]*","");
                for(String part:text.split(";")) {
                    String query=part.trim(); if(query.isEmpty()) continue;
                    if(!query.toUpperCase(Locale.ROOT).startsWith("SELECT ")) throw new IllegalArgumentException("Preflight must contain SELECT only");
                    try(Statement statement=connection.createStatement()) {
                        statement.setQueryTimeout(5);
                        try(ResultSet rows=statement.executeQuery(query)) {
                            int found=0; while(rows.next()) found++;
                            System.out.println("PASS: preflight SELECT; result rows="+found);
                        }
                    }
                }
            }
            try(SqlSession session=new SqlSessionFactoryBuilder().build(configuration).openSession(connection)) {
                int count=((Number)session.selectOne("admin.claim_schema_objects")).intValue();
                Map<String,Object> p=new HashMap<String,Object>(); p.put("as_state","1");
                List<?> claims=session.selectList(count==8 ? "admin.as_admin_list" : "admin.as_admin_list_legacy",p);
                System.out.println("PASS: claim schema prerequisites="+count+"/8; list rows="+claims.size()+"; legacy="+(count!=8));
                p.put("start",1); p.put("end",20); p.put("keyword",null);
                List<Map<String,Object>> goods=session.selectList("admin.goods_list",p);
                System.out.println("PASS: admin goods list rows="+goods.size());
                if(!goods.isEmpty()) {
                    p.put("IDX",goods.get(0).get("GOODS_NO"));
                    if(session.selectOne("admin.goods_edit",p)==null) throw new AssertionError("Product edit read failed");
                    System.out.println("PASS: admin product edit read");
                }
                p.put("keyword","__no_product_29Oct2026__");
                if(!session.selectList("admin.goods_list",p).isEmpty()) throw new AssertionError("Search filter failed");
                System.out.println("PASS: product search filter; read-only transaction, no DDL/DML");
                session.rollback(true);
            }
        } catch(SQLException ex) {
            System.err.println("Oracle failure code="+ex.getErrorCode()+"; account/connection details omitted");
            System.exit(2);
        }
    }
}
