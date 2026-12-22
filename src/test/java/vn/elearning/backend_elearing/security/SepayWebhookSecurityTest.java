package vn.elearning.backend_elearing.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.elearning.backend_elearing.payments.controller.SepayWebhookController;
import vn.elearning.backend_elearing.payments.service.SepayWebhookService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Webhook SePay đi qua bộ lọc bảo mật thật: không cần JWT, chỉ POST, header "Apikey" không bị coi là Bearer. */
@WebMvcTest(controllers = SepayWebhookController.class)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class, AllowAllUserAccessChecker.class})
@TestPropertySource(properties = "jwt.secret=" + SepayWebhookSecurityTest.SECRET)
class SepayWebhookSecurityTest {

    static final String SECRET =
            "test-secret-key-for-sepay-webhook-security-test-must-be-at-least-64-bytes-0123456789";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SepayWebhookService webhookService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @Test
    void sepayCallWithoutJwt_reachesController() throws Exception {
        when(webhookService.isAuthorized("Apikey good")).thenReturn(true);

        mockMvc.perform(post("/api/v1/payments/sepay/webhook").header("Authorization", "Apikey good")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":1,\"transferType\":\"in\",\"transferAmount\":1000,\"content\":\"x\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(webhookService).handle(any(), anyString());
    }

    @Test
    void wrongKey_rejectedByController() throws Exception {
        mockMvc.perform(post("/api/v1/payments/sepay/webhook").header("Authorization", "Apikey bad")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(9604));

        verify(webhookService, never()).handle(any(), anyString());
    }

    @Test
    void otherMethodsOnWebhookPath_stillNeedLogin() throws Exception {
        mockMvc.perform(get("/api/v1/payments/sepay/webhook"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1005));
    }
}
