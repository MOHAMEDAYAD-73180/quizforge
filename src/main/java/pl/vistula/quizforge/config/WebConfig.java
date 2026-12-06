package pl.vistula.quizforge.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import pl.vistula.quizforge.auth.AuthInterceptor;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;

    public WebConfig(AuthInterceptor authInterceptor) {
        this.authInterceptor = authInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Everything for teachers needs a login. Student endpoints (/api/public/**) do not.
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/teacher/**", "/api/auth/me", "/api/auth/logout");
    }
}
