package vn.elearning.backend_elearing.admin.controller;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.admin.dto.response.AdminKpiResponse;
import vn.elearning.backend_elearing.admin.service.AdminDashboardService;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminDashboardControllerTest {

    @Test
    void returnsKpis() throws Exception {
        AdminDashboardService service = mock(AdminDashboardService.class);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminDashboardController(service)).build();
        when(service.getKpis()).thenReturn(new AdminKpiResponse(35, 17, 10, 2, 3));

        mockMvc.perform(get("/api/v1/admin/kpis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Lấy số liệu tổng quan thành công"))
                .andExpect(jsonPath("$.data.totalUsers").value(35))
                .andExpect(jsonPath("$.data.totalStudents").value(17))
                .andExpect(jsonPath("$.data.totalTeachers").value(10))
                .andExpect(jsonPath("$.data.pendingCourses").value(2))
                .andExpect(jsonPath("$.data.publishedCourses").value(3));
    }
}
