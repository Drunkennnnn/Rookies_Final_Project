import java.io.*;
import java.sql.*;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.*;

/** Read-only Oracle checks. Args: private datasource XML, AdminPost_SQL.xml.
 * No row content or credentials are printed. No DML, DDL, or sequences are executed. */
public class VerifyAdminPostsReadOnly {
    public static void main(String[] args) throws Exception {
        NodeList nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(new File(args[0])).getElementsByTagName("property");
        Properties props = new Properties(); String url = null;
        for (int i = 0; i < nodes.getLength(); i++) {
            Element node = (Element) nodes.item(i);
            String name = node.getAttribute("name"), value = node.getAttribute("value");
            if ("url".equals(name)) url = value;
            if ("username".equals(name)) props.setProperty("user", value);
            if ("password".equals(name)) props.setProperty("password", value);
        }
        props.setProperty("oracle.net.CONNECT_TIMEOUT", "4000");
        props.setProperty("oracle.jdbc.ReadTimeout", "5000");
        Configuration config = new Configuration(); config.setDefaultStatementTimeout(5);
        try (InputStream mapper = new FileInputStream(args[1])) {
            new XMLMapperBuilder(mapper, config, args[1], config.getSqlFragments()).parse();
        }
        int failed = 0;
        try (Connection connection = DriverManager.getConnection(url, props)) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) { statement.execute("SET TRANSACTION READ ONLY"); }
            try (SqlSession session = new SqlSessionFactoryBuilder().build(config).openSession(connection)) {
                for (String kind : new String[]{"REVIEW", "GOODS_QNA", "QNA", "FAQ", "NOTICE", "EVENT"}) {
                    Map<String,Object> p = new HashMap<String,Object>();
                    p.put("kind", kind); p.put("keyword", ""); p.put("start", 1); p.put("end", 20);
                    try {
                        session.selectOne("adminPost.count", p);
                        List<Map<String,Object>> rows = session.selectList("adminPost.list", p);
                        p.put("postNo", rows.isEmpty() ? -1 : rows.get(0).get("POST_NO"));
                        Map<String,Object> detail = session.selectOne("adminPost.detail", p);
                        if (detail != null) {
                            for (String key : new String[]{"POST_CONTENT", "POST_ANSWER"}) {
                                if (detail.get(key) != null && !(detail.get(key) instanceof String))
                                    throw new IllegalStateException("Text was not materialized");
                            }
                        }
                        p.put("keyword", UUID.randomUUID().toString());
                        session.selectOne("adminPost.count", p);
                        session.selectList("adminPost.list", p);
                        System.out.println("PASS: " + kind + " count/list/detail/search SELECTs");
                    } catch (RuntimeException ex) {
                        Throwable cause = ex; Integer errorCode = null;
                        while (cause != null) {
                            if (cause instanceof SQLException) errorCode = ((SQLException) cause).getErrorCode();
                            cause = cause.getCause();
                        }
                        System.out.println("FAIL: " + kind + "; Oracle code=" + errorCode);
                        failed++;
                    }
                }
                session.rollback(true);
            }
        } catch (SQLException ex) {
            System.err.println("Connection failure; Oracle code=" + ex.getErrorCode()); System.exit(2);
        }
        if (failed > 0) System.exit(1);
    }
}
