import java.io.File;
import java.sql.*;
import java.util.Properties;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

/** Metadata only. Never prints connection settings, account rows or SQL error text. */
class InspectAdminAccountMetadata {
    private static void query(Connection c, String label, String sql) throws SQLException {
        System.out.println("[" + label + "]");
        try (Statement s = c.createStatement()) {
            s.setQueryTimeout(8);
            try (ResultSet r = s.executeQuery(sql)) {
                int n = r.getMetaData().getColumnCount();
                while (r.next()) {
                    StringBuilder line = new StringBuilder();
                    for (int i = 1; i <= n; i++) {
                        if (i > 1) line.append('\t');
                        line.append(r.getString(i));
                    }
                    System.out.println(line);
                }
            }
        }
    }
    public static void main(String[] args) throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        NodeList nodes = f.newDocumentBuilder().parse(new File(args[0])).getElementsByTagName("property");
        Properties p = new Properties();
        String url = null;
        for (int i = 0; i < nodes.getLength(); i++) {
            Element e = (Element) nodes.item(i);
            String name = e.getAttribute("name"), value = e.getAttribute("value");
            if ("url".equals(name)) url = value;
            if ("username".equals(name)) p.setProperty("user", value);
            if ("password".equals(name)) p.setProperty("password", value);
        }
        p.setProperty("oracle.net.CONNECT_TIMEOUT", "4000");
        p.setProperty("oracle.jdbc.ReadTimeout", "8000");
        DriverManager.setLoginTimeout(5);
        try (Connection c = DriverManager.getConnection(url, p)) {
            c.setAutoCommit(false);
            try {
                try (Statement s = c.createStatement()) { s.execute("SET TRANSACTION READ ONLY"); }
                System.out.println("READ_ONLY=true");
                System.out.println("VERSION=" + c.getMetaData().getDatabaseProductVersion());
                query(c, "tables", "SELECT TABLE_NAME FROM USER_TABLES ORDER BY TABLE_NAME");
                query(c, "admin-like objects", "SELECT OBJECT_NAME, OBJECT_TYPE FROM USER_OBJECTS "
                    + "WHERE UPPER(OBJECT_NAME) LIKE '%ADMIN%' ORDER BY OBJECT_NAME, OBJECT_TYPE");
                query(c, "account/role-like columns", "SELECT TABLE_NAME,COLUMN_NAME,DATA_TYPE,DATA_LENGTH,CHAR_LENGTH,NULLABLE "
                    + "FROM USER_TAB_COLUMNS WHERE REGEXP_LIKE(COLUMN_NAME,'ADMIN|ROLE|AUTH|PASS|LOGIN|GRADE','i') "
                    + "ORDER BY TABLE_NAME,COLUMN_ID");
                query(c, "history metadata", "SELECT TABLE_NAME,COLUMN_NAME,DATA_TYPE,DATA_LENGTH,NULLABLE "
                    + "FROM USER_TAB_COLUMNS WHERE TABLE_NAME='AS_LIST' ORDER BY COLUMN_ID");
                query(c, "visible admin synonyms", "SELECT SYNONYM_NAME FROM ALL_SYNONYMS "
                    + "WHERE UPPER(SYNONYM_NAME) LIKE '%ADMIN%' ORDER BY SYNONYM_NAME");
            } finally { c.rollback(); }
        } catch (SQLException e) {
            System.out.println("DB_CHECK_FAILED sqlState=" + e.getSQLState() + " vendorCode=" + e.getErrorCode());
            System.exit(2);
        }
    }
}
