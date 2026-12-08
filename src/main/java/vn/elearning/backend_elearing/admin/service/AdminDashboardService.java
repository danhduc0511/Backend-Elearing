package vn.elearning.backend_elearing.admin.service;

import vn.elearning.backend_elearing.admin.dto.response.AdminKpiResponse;

/**
 * Số liệu tổng quan cho Dashboard admin.
 */
public interface AdminDashboardService {

    AdminKpiResponse getKpis();
}
