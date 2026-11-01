package stu.common.image;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.util.UUID;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

@Service("productImageService")
public class ProductImageService {
    @Resource(name="productImageDao") private ProductImageDao dao;
    @Resource(name="orderTransactionTemplate") private TransactionTemplate transaction;

    public String upload(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("이미지 파일을 선택해 주세요.");
        if (file.getSize() > ProductImageFormat.MAX_BYTES)
            throw new IllegalArgumentException("이미지는 100,000,000바이트 이하로 등록해 주세요.");
        String original = file.getOriginalFilename();
        if (original == null) original = "image";
        original = original.replace('\\','/');
        original = original.substring(original.lastIndexOf('/')+1);
        if (original.isEmpty() || original.codePointCount(0,original.length()) > 255)
            throw new IllegalArgumentException("원본 파일명을 255자 이내로 지정해 주세요.");
        final String originalName = original;
        try (BufferedInputStream data = new BufferedInputStream(file.getInputStream())) {
            final String type = ProductImageFormat.detect(data);
            final String stored = "blob-" + UUID.randomUUID().toString().replace("-","")
                    + ProductImageFormat.extension(type);
            transaction.execute(status -> {
                if (dao.insert(stored,originalName,type,file.getSize(),data) != 1)
                    throw new IllegalStateException("이미지가 저장되지 않았습니다.");
                return null;
            });
            return stored;
        }
    }
    public boolean exists(String name) {
        return ProductImageFormat.validName(name) && dao.exists(name);
    }
    public boolean write(String name, ProductImageDao.Sink sink) throws IOException {
        return ProductImageFormat.validName(name) && dao.write(name,sink);
    }
}
