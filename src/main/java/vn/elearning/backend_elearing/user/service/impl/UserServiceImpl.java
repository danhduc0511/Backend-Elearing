package vn.elearning.backend_elearing.user.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.user.dto.request.CreateUserRequest;
import vn.elearning.backend_elearing.user.dto.request.UpdateUserRequest;
import vn.elearning.backend_elearing.user.dto.response.UserResponse;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;
import vn.elearning.backend_elearing.user.service.UserService;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;

    @Transactional
    @Override
    public UserResponse createUser(CreateUserRequest request) {
        if(userRepository.existsByEmail(request.email())){
            throw new AppException(ErrorCode.USER_EXSITED);
        }
        //Tạo user
        User user =User.builder()
                .email(request.email())
                .password(request.password())
                .fullName(request.fullName())
                .birthDate(request.birthDate())
                .phoneNumber(request.phoneNumber())
                .build();
        userRepository.save(user);
        return toUserResponse(user);
    }

    @Override
    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request) {
        User user = userRepository.findUserByEmail(request.email());
        if (request.email() != null) {
            if (userRepository.existsByEmail(request.email())) {
                throw new AppException(ErrorCode.USER_EXSITED);
            }
            user.setEmail(request.email());
        }
        if (request.fullName() != null) {
            user.setFullName(request.fullName());
        }
        if (request.phoneNumber() != null) {
            user.setPhoneNumber(request.phoneNumber());
        }
        if (request.bio() != null) {
            user.setBio(request.bio());
        }
        if(request.birthDate() != null){
            user.setBirthDate(request.birthDate());
        }
        User newUser = userRepository.save(user);
        return toUserResponse(newUser);
    }




    private UserResponse toUserResponse(User user){
        return UserResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .phoneNumber(user.getPhoneNumber())
                .bio(user.getBio())
                .role(user.getRole().name())
                .userStatus(user.getStatus().name())
                .createdAt(user.getCreatedAt())
                .build();
    }
}
