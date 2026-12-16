package vn.elearning.backend_elearing.comon.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Đặt userId (subject của access token) vào MDC ngay sau khi Spring Security xác thực token,
 * để mọi dòng log còn lại của request mang uid. Không là bean: chỉ chạy trong chuỗi Security.
 * RequestLoggingFilter dọn MDC khi request kết thúc.
 */
public class AuthenticatedUserMdcFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwt && jwt.getToken().getSubject() != null) {
            MDC.put(RequestLoggingFilter.MDC_USER_ID, jwt.getToken().getSubject());
        }
        chain.doFilter(request, response);
    }
}
