package stu.common.image;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.annotation.Resource;
import javax.sql.DataSource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import stu.common.dao.AbstractDao;

/** Metadata uses MyBatis; binary data stays inside JDBC callbacks while the connection is open. */
@Repository("productImageDao")
public class ProductImageDao extends AbstractDao {
    private JdbcTemplate jdbc;
    @Resource(name="dataSource")
    public void setImageDataSource(DataSource source) { jdbc = new JdbcTemplate(source); }

    public boolean exists(String name) {
        return ((Number) selectOne("productImage.exists", name)).intValue() > 0;
    }
    public int insert(String name, String original, String type, long size, InputStream content) {
        return jdbc.execute((ConnectionCallback<Integer>) connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO PRODUCT_IMAGE_BLOB "
                    + "(IMAGE_ID,STORED_NAME,ORIGINAL_NAME,CONTENT_TYPE,FILE_SIZE,IMAGE_DATA,CREATED_AT) "
                    + "VALUES (PRODUCT_IMAGE_BLOB_SEQ.NEXTVAL,?,?,?,?,?,SYSDATE)")) {
                statement.setString(1, name);
                statement.setString(2, original);
                statement.setString(3, type);
                statement.setLong(4, size);
                statement.setBinaryStream(5, content, size);
                return statement.executeUpdate();
            }
        });
    }

    public interface Sink {
        void write(String contentType, long length, InputStream data) throws IOException;
    }
    public boolean write(String name, Sink sink) throws IOException {
        try {
            return jdbc.execute((ConnectionCallback<Boolean>) connection -> {
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT CONTENT_TYPE,FILE_SIZE,IMAGE_DATA FROM PRODUCT_IMAGE_BLOB WHERE STORED_NAME=?")) {
                    statement.setString(1, name);
                    try (ResultSet rows = statement.executeQuery()) {
                        if (!rows.next()) return false;
                        String type = rows.getString("CONTENT_TYPE");
                        long size = rows.getLong("FILE_SIZE");
                        // Read metadata first: do not access other columns while the binary stream is open.
                        try (InputStream data = rows.getBinaryStream("IMAGE_DATA")) {
                            if (data == null) throw new IllegalStateException("이미지 원본이 없습니다.");
                            sink.write(type, size, data);
                        } catch (IOException error) { throw new UncheckedIOException(error); }
                        return true;
                    }
                }
            });
        } catch (UncheckedIOException error) { throw error.getCause(); }
    }
}
