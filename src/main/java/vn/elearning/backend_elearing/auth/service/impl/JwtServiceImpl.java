package vn.elearning.backend_elearing.auth.service.impl;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import vn.elearning.backend_elearing.auth.enums.TokenType;
import vn.elearning.backend_elearing.auth.service.JwtService;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;

@RequiredArgsConstructor
@Service
public class JwtServiceImpl  implements JwtService {
    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${jwt.access-token-expiration}")
    private long accessTokenExpiration;

    @Value("${jwt.refresh-token-expiration}")
    private long refreshTokenExpiration;

    @Override
    public String generateAccessToken(Long userId, String role) {
        JWSHeader jwsHeader = new JWSHeader(JWSAlgorithm.HS512);
        Date issueDate = new Date();
        Date expirationDate = new Date(Instant.now().plus(accessTokenExpiration, ChronoUnit.SECONDS).toEpochMilli());
        String jwtId = UUID.randomUUID().toString();
        JWTClaimsSet claimsSet = new JWTClaimsSet.Builder()
                .subject(userId.toString())
                .issueTime(issueDate)
                .expirationTime(expirationDate)
                .jwtID(jwtId)
                .claim("tokenType", TokenType.ACCESS_TOKEN)
                .claim("authorities", role)
                .build();
        Payload payload = new Payload(claimsSet.toJSONObject());
        JWSObject jwsObject = new JWSObject(jwsHeader, payload);
        try {
            jwsObject.sign(new MACSigner(secretKey.getBytes(StandardCharsets.UTF_8)));
            return jwsObject.serialize();
        } catch (Exception e) {
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
        }
    }

    @Override
    public String generateRefreshToken(Long userId) {
        JWSHeader jwsHeader = new JWSHeader(JWSAlgorithm.HS512);
        Date issueDate = new Date();
        Date expirationDate = new Date(Instant.now().plus(refreshTokenExpiration, ChronoUnit.DAYS).toEpochMilli());
        String jwtId = UUID.randomUUID().toString();
        JWTClaimsSet claimsSet = new JWTClaimsSet.Builder()
                .subject(userId.toString())
                .issueTime(issueDate)
                .expirationTime(expirationDate)
                .jwtID(jwtId)
                .claim("tokenType", TokenType.REFRESH_TOKEN)
                .build();
        Payload payload = new Payload(claimsSet.toJSONObject());
        JWSObject jwsObject = new JWSObject(jwsHeader, payload);
        try {
            jwsObject.sign(new MACSigner(secretKey.getBytes(StandardCharsets.UTF_8)));
            return jwsObject.serialize();
        } catch (Exception e) {
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
        }
    }
}
