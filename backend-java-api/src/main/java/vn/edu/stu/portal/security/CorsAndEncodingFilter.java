package vn.edu.stu.portal.security;

import vn.edu.stu.portal.config.AppConfig;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Filter #1 in web.xml:
 * Forces UTF-8 encoding, attaches security headers, and configures CORS for Portal 1 (HTML/JS) & Portal 2 (MVC BFF).
 */
public class CorsAndEncodingFilter implements Filter {

    private List<String> allowedOrigins;

    @Override
    public void init(FilterConfig filterConfig) {
        this.allowedOrigins = AppConfig.getInstance().getCorsAllowedOrigins();
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        request.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());

        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        // Security headers
        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setHeader("X-Frame-Options", "SAMEORIGIN");
        resp.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");

        // CORS handling
        String origin = req.getHeader("Origin");
        if (origin != null && !origin.isBlank()) {
            if (isOriginAllowed(origin)) {
                resp.setHeader("Access-Control-Allow-Origin", origin);
                resp.setHeader("Vary", "Origin");
                resp.setHeader("Access-Control-Allow-Credentials", "true");
            }
        } else if (allowedOrigins.contains("*")) {
            resp.setHeader("Access-Control-Allow-Origin", "*");
        }

        resp.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, PATCH, DELETE, OPTIONS");
        resp.setHeader("Access-Control-Allow-Headers",
                "Authorization, Content-Type, Accept, Origin, X-Requested-With, X-Forwarded-For, Cache-Control");
        resp.setHeader("Access-Control-Expose-Headers", "Content-Disposition, Retry-After");
        resp.setHeader("Access-Control-Max-Age", "3600");

        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) {
            resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
            return;
        }

        chain.doFilter(request, response);
    }

    private boolean isOriginAllowed(String origin) {
        if (allowedOrigins == null || allowedOrigins.isEmpty() || allowedOrigins.contains("*")) {
            return true;
        }
        return allowedOrigins.stream().anyMatch(o -> o.equalsIgnoreCase(origin));
    }

    @Override
    public void destroy() {
        // nothing to clean up
    }
}
