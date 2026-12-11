package stu.admin.goods;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import stu.common.image.ProductImageService;
import stu.common.image.ProductImageFormat;
import stu.admin.upload.AdminUploadPolicy;
import org.springframework.web.multipart.MultipartFile;
import stu.common.login.LoginRequired;

@Controller
@LoginRequired(LoginRequired.Identity.ADMIN)
public class AdminProductImageController {
    @Resource(name="productImageService") private ProductImageService images;
    @RequestMapping(value="/adminProductImageUpload.do",method=RequestMethod.POST,
            produces="application/json;charset=UTF-8")
    @ResponseBody
    public Map<String,Object> upload(MultipartHttpServletRequest multipart,
            HttpServletRequest request,HttpServletResponse response) {
        return save(multipart.getFile("upload"), request, response, ProductImageFormat.MAX_BYTES);
    }

    @RequestMapping(value="/adminEventImageUpload.do",method=RequestMethod.POST,
            produces="application/json;charset=UTF-8")
    @ResponseBody
    public Map<String,Object> eventUpload(MultipartHttpServletRequest multipart,
            HttpServletRequest request,HttpServletResponse response) {
        return save(multipart.getFile("upload"), request, response, AdminUploadPolicy.EVENT_IMAGE_MAX_BYTES);
    }

    private Map<String,Object> save(MultipartFile file,HttpServletRequest request,
            HttpServletResponse response,long maxBytes) {
        Map<String,Object> result = new LinkedHashMap<String,Object>();
        try {
            AdminUploadPolicy.imageName(file,maxBytes);
            String name = images.upload(file);
            result.put("uploaded",1); result.put("fileName",name);
            result.put("url",request.getContextPath()+"/file/"+name);
        } catch (IllegalArgumentException error) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            failure(result,error.getMessage());
        } catch (IOException | DataAccessException | IllegalStateException error) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            failure(result,"이미지를 저장하지 못했습니다. 서버의 이미지 저장 설정과 DB 상태를 확인해 주세요.");
        }
        return result;
    }
    private void failure(Map<String,Object> result,String message) {
        result.put("uploaded",0);
        Map<String,String> error = new LinkedHashMap<String,String>();
        error.put("message",message); result.put("error",error);
    }
}
