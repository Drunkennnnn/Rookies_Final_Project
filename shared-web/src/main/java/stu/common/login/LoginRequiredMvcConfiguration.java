package stu.common.login;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.handler.MappedInterceptor;

/** Discovered by the existing stu component scan in both WARs, including local XML configs. */
@Configuration
public class LoginRequiredMvcConfiguration {
    @Bean
    public MappedInterceptor loginRequiredMapping() {
        return new MappedInterceptor(new String[]{"/**"}, new LoginRequiredInterceptor());
    }
}
