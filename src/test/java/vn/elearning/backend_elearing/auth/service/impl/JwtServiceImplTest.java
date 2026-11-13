package vn.elearning.backend_elearing.auth.service.impl;

import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceImplTest {
    private static final String SECRET = "test-only-secret-".repeat(4);
    private JwtServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new JwtServiceImpl();
        ReflectionTestUtils.setField(service, "secretKey", SECRET);
        ReflectionTestUtils.setField(service, "accessTokenExpiration", 3600L);
        ReflectionTestUtils.setField(service, "refreshTokenExpiration", 14L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ACCESS_TOKEN", "REFRESH_TOKEN"})
    void signingFailureReturnsSpecificErrorCode(String type) {
        ReflectionTestUtils.setField(service, "secretKey", "too-short-for-hs512");

        AppException exception = assertThrows(AppException.class, () -> generate(type));

        assertEquals(ErrorCode.TOKEN_GENERATION_FAILED, exception.getErrorCode());
        assertEquals(500, exception.getErrorCode().getStatus().value());
        assertEquals(ErrorCode.TOKEN_GENERATION_FAILED.getMessage(), exception.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ACCESS_TOKEN", "REFRESH_TOKEN"})
    void validKeyStillProducesSignedTokenWithExpectedIdentityAndType(String type) throws Exception {
        SignedJWT token = SignedJWT.parse(generate(type));

        assertTrue(token.verify(new MACVerifier(SECRET.getBytes(StandardCharsets.UTF_8))));
        assertEquals("42", token.getJWTClaimsSet().getSubject());
        assertEquals(type, token.getJWTClaimsSet().getStringClaim("tokenType"));
        assertTrue(token.getJWTClaimsSet().getExpirationTime().after(token.getJWTClaimsSet().getIssueTime()));
    }

    private String generate(String type) {
        return type.equals("ACCESS_TOKEN")
                ? service.generateAccessToken(42L, "TEACHER")
                : service.generateRefreshToken(42L);
    }
}
