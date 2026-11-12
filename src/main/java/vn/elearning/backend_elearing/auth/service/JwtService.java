package vn.elearning.backend_elearing.auth.service;

public interface JwtService {
    String generateAccessToken(Long userId,String role);
    String generateRefreshToken(Long userId);
}
