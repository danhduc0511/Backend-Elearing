package vn.elearning.backend_elearing.user.service;

import org.springframework.data.domain.Page;
import vn.elearning.backend_elearing.user.dto.request.CreateUserRequest;
import vn.elearning.backend_elearing.user.dto.request.UpdateUserRequest;
import vn.elearning.backend_elearing.user.dto.response.UserResponse;

public interface UserService {
    UserResponse createUser(CreateUserRequest request);
    UserResponse updateUser(Long id, UpdateUserRequest request);
    Page<UserResponse> getAllUser(int page, int size, String sortBy, String direction);
    UserResponse getUserById(Long id);
    UserResponse deleteUser(Long id);
}
