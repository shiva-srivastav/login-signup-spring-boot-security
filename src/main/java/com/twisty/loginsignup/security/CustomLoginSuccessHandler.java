package com.twisty.loginsignup.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class CustomLoginSuccessHandler implements AuthenticationSuccessHandler {

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException, ServletException {

        // Get roles of the logged-in user
        var authorities = authentication.getAuthorities();

        String redirectUrl = "/";

        if (authorities.contains(new SimpleGrantedAuthority("ROLE_ADMIN"))) {
            redirectUrl = "/admin/hello";
        } else if (authorities.contains(new SimpleGrantedAuthority("ROLE_SELLER"))) {
            redirectUrl = "/seller/hello";
        } else if (authorities.contains(new SimpleGrantedAuthority("ROLE_BUYER"))) {
            redirectUrl = "/buyer/hello";
        }

        response.sendRedirect(redirectUrl);
    }
}
