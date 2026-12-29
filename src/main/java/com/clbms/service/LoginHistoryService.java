
package com.clbms.service;

import com.clbms.entity.LoginHistory;
import com.clbms.repository.LoginHistoryRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class LoginHistoryService implements LogoutHandler {

    private final LoginHistoryRepository historyRepository;

    public LoginHistoryService(LoginHistoryRepository historyRepository) {
        this.historyRepository = historyRepository;
    }

    // Record successful login
    @Transactional
    public void recordSuccessfulLogin(
            HttpServletRequest request,
            Authentication authentication) {

        HttpSession session = request.getSession(true);

        LoginHistory history = new LoginHistory();
        history.username = authentication.getName();
        history.ipAddress = getIpAddress(request);
        history.userAgent = getUserAgent(request);
        history.sessionId = session.getId();
        history.loginAt = Instant.now();
        history.status = "SUCCESS";

        historyRepository.save(history);
    }

    // Record failed login
    @Transactional
    public void recordFailedLogin(
            HttpServletRequest request,
            String username) {

        LoginHistory history = new LoginHistory();
        history.username = username == null ? "Unknown" : username;
        history.ipAddress = getIpAddress(request);
        history.userAgent = getUserAgent(request);
        history.loginAt = Instant.now();
        history.status = "FAILED";

        historyRepository.save(history);
    }

    // Record logout
    @Override
    @Transactional
    public void logout(
            HttpServletRequest request,
            jakarta.servlet.http.HttpServletResponse response,
            Authentication authentication) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return;
        }

        String sessionId = session.getId();

        historyRepository
                .findTopBySessionIdAndLogoutAtIsNullOrderByLoginAtDesc(sessionId)
                .ifPresent(history -> {
                    history.logoutAt = Instant.now();
                    historyRepository.save(history);
                });

        // Invalidate the session after recording logout.
        session.invalidate();
    }

    private String getIpAddress(HttpServletRequest request) {
        return request.getRemoteAddr() == null
                ? "" : request.getRemoteAddr();
    }

    private String getUserAgent(HttpServletRequest request) {
        String agent = request.getHeader("User-Agent");
        return agent == null ? "" : agent;
    }
}
