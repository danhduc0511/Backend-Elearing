package vn.elearning.backend_elearing.user.service;

import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.user.dto.request.CreateUserRequest;
import vn.elearning.backend_elearing.user.dto.request.UpdateUserRequest;
import vn.elearning.backend_elearing.user.dto.response.MyProfileResponse;
import vn.elearning.backend_elearing.user.dto.response.UserResponse;

public interface UserService {
    UserResponse createUser(CreateUserRequest request);
    UserResponse updateUser(Long id, UpdateUserRequest request);
    PageResponse<UserResponse> getAllUser(int page, int size, String sortBy, String direction);
    UserResponse getUserById(Long id);
    MyProfileResponse getMe(Long userId);
    UserResponse deleteUser(Long id);
}
