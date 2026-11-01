import java.io.BufferedInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.sql.*;
import java.util.*;
import java.util.stream.Stream;
import stu.common.image.ProductImageFormat;

/** Operator tool: default --plan never loads JDBC or connects to a database. */
public final class ProductImageBlobImport {
    private final Map<String,Integer> counts=new LinkedHashMap<String,Integer>();
    private void report(String state,String name) {
        counts.put(state,counts.containsKey(state)?counts.get(state)+1:1);
        System.out.println(state+" "+name);
    }
    public static void main(String[] args) {
        int code;
        try { code=new ProductImageBlobImport().run(args); }
        catch (Exception error) {
            // Do not echo driver exceptions, URLs or credentials.
            System.err.println("FAILED: "+error.getClass().getSimpleName()+"; check arguments, permissions and DB setup.");
            code=2;
        }
        if (code!=0) System.exit(code);
    }
    private int run(String[] args) throws Exception {
        boolean apply=false,modeSeen=false;
        String directory=null,manifest=null;
        for (int i=0;i<args.length;i++) {
            if ("--apply".equals(args[i]) || "--plan".equals(args[i])) {
                if (modeSeen) throw new IllegalArgumentException("Choose one mode");
                modeSeen=true; apply="--apply".equals(args[i]);
            } else if ("--directory".equals(args[i]) && i+1<args.length) directory=args[++i];
            else if ("--manifest".equals(args[i]) && i+1<args.length) manifest=args[++i];
            else throw new IllegalArgumentException("Unknown/missing argument");
        }
        if (directory==null) {
            System.out.println("Usage: ProductImageBlobImport [--plan|--apply] --directory FOLDER [--manifest UTF8_FILE]");
            return 2;
        }
        Path base=Paths.get(directory).toRealPath();
        if (!Files.isDirectory(base)) throw new IllegalArgumentException("Not a directory");
        Set<String> names=new LinkedHashSet<String>();
        if (manifest!=null) {
            for (String line:Files.readAllLines(Paths.get(manifest),StandardCharsets.UTF_8)) {
                if (line.startsWith("\uFEFF")) line=line.substring(1);
                if (!line.trim().isEmpty() && !line.trim().startsWith("#")) names.add(line.trim());
            }
        } else {
            // Never recurse or discover other folders.
            try (Stream<Path> paths=Files.list(base)) {
                paths.filter(Files::isRegularFile).map(p->p.getFileName().toString()).sorted().forEach(names::add);
            }
        }
        System.out.println((apply?"APPLY":"PLAN (NO DB CONNECTION)")+" selected="+names.size());
        List<Path> candidates=new ArrayList<Path>();
        for (String name:names) {
            if (!ProductImageFormat.validName(name)) { report("INVALID_NAME","[not printed]"); continue; }
            try {
                Path file=base.resolve(name);
                if (!Files.isRegularFile(file)) { report("MISSING",name); continue; }
                Path real=file.toRealPath();
                if (!real.startsWith(base)) { report("OUTSIDE_DIRECTORY",name); continue; }
                long size=Files.size(real);
                if (size==0 || size>ProductImageFormat.MAX_BYTES) { report("INVALID_SIZE",name); continue; }
                try (BufferedInputStream data=new BufferedInputStream(Files.newInputStream(real))) {
                    ProductImageFormat.detect(data);
                } catch (IllegalArgumentException error) { report("UNSUPPORTED",name); continue; }
                candidates.add(file);
                if (!apply) report("CANDIDATE",name);
            } catch (java.io.IOException error) { report("FAILED_FILE",name); }
        }
        if (apply) {
            String url=environment("PRODUCT_IMAGE_JDBC_URL");
            String user=environment("PRODUCT_IMAGE_DB_USER");
            String password=environment("PRODUCT_IMAGE_DB_PASSWORD");
            Class.forName("oracle.jdbc.OracleDriver");
            try (Connection connection=DriverManager.getConnection(url,user,password)) {
                connection.setAutoCommit(false);
                for (Path file:candidates) {
                    String name=file.getFileName().toString();
                    try {
                        Path real=file.toRealPath();
                        if (!real.startsWith(base)) { report("OUTSIDE_DIRECTORY",name); continue; }
                        byte[] digest;
                        try (InputStream data=Files.newInputStream(real)) { digest=sha256(data); }
                        String previous=existing(connection,name,digest);
                        if (previous!=null) { connection.rollback(); report(previous,name); continue; }
                        try (BufferedInputStream data=new BufferedInputStream(Files.newInputStream(real))) {
                            String type=ProductImageFormat.detect(data);
                            long size=Files.size(real);
                            if (size==0 || size>ProductImageFormat.MAX_BYTES) {
                                connection.rollback(); report("INVALID_SIZE",name); continue;
                            }
                            try (PreparedStatement statement=connection.prepareStatement(
                                    "INSERT INTO PRODUCT_IMAGE_BLOB "
                                    +"(IMAGE_ID,STORED_NAME,ORIGINAL_NAME,CONTENT_TYPE,FILE_SIZE,IMAGE_DATA,CREATED_AT) "
                                    +"VALUES (PRODUCT_IMAGE_BLOB_SEQ.NEXTVAL,?,?,?,?,?,SYSDATE)")) {
                                statement.setString(1,name);
                                // Historical original names are unknown; never invent them.
                                statement.setString(2,name);
                                statement.setString(3,type);
                                statement.setLong(4,size);
                                statement.setBinaryStream(5,data,size);
                                if (statement.executeUpdate()!=1) throw new SQLException("Unexpected row count");
                            }
                        }
                        connection.commit(); report("IMPORTED",name);
                    } catch (SQLException error) {
                        connection.rollback();
                        if (error.getErrorCode()==1) {
                            // Concurrent importer: unique-name conflict, compare actual BLOB again.
                            Path real=file.toRealPath();
                            if (!real.startsWith(base)) { report("OUTSIDE_DIRECTORY",name); continue; }
                            byte[] digest;
                            try (InputStream data=Files.newInputStream(real)) { digest=sha256(data); }
                            String previous=existing(connection,name,digest);
                            connection.rollback();
                            if (previous!=null) { report(previous,name); continue; }
                        }
                        report("FAILED_SQL_"+error.getErrorCode(),name);
                    } catch (Exception error) {
                        connection.rollback(); report("FAILED_FILE",name);
                    }
                }
            }
        }
        System.out.println("COUNTS "+counts);
        for (String state:counts.keySet())
            if (!Arrays.asList("CANDIDATE","IMPORTED","SKIPPED_IDENTICAL").contains(state)) return 1;
        return 0;
    }
    private static String environment(String name) {
        String value=System.getenv(name);
        if (value==null || value.isEmpty()) throw new IllegalArgumentException("Missing environment variable");
        return value;
    }
    private static String existing(Connection connection,String name,byte[] digest) throws Exception {
        try (PreparedStatement statement=connection.prepareStatement(
                "SELECT IMAGE_DATA FROM PRODUCT_IMAGE_BLOB WHERE STORED_NAME=?")) {
            statement.setString(1,name);
            try (ResultSet rows=statement.executeQuery()) {
                if (!rows.next()) return null;
                try (InputStream data=rows.getBinaryStream(1)) {
                    return data!=null && Arrays.equals(digest,sha256(data)) ? "SKIPPED_IDENTICAL" : "CONFLICT";
                }
            }
        }
    }
    private static byte[] sha256(InputStream data) throws Exception {
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        byte[] buffer=new byte[8192]; int n;
        while ((n=data.read(buffer))!=-1) digest.update(buffer,0,n);
        return digest.digest();
    }
}
