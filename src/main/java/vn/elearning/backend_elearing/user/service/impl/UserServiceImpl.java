package vn.elearning.backend_elearing.user.service.impl;

import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.auth.repository.TokenRepository;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.security.UserAccessChecker;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.service.FileService;
import vn.elearning.backend_elearing.user.dto.request.CreateUserRequest;
import vn.elearning.backend_elearing.user.dto.request.UpdateUserRequest;
import vn.elearning.backend_elearing.user.dto.response.MyProfileResponse;
import vn.elearning.backend_elearing.user.dto.response.UserResponse;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;
import vn.elearning.backend_elearing.user.service.UserService;

import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private final PasswordEncoder passwordEncoder;
    private static final Set<String> SORT_FIELDS =
            Set.of("id", "birthDate", "createdAt", "status");

    private final UserRepository userRepository;
    private final FileService fileService;
    private final TokenRepository tokenRepository;
    private final UserAccessChecker userAccessChecker;
    private final AuditLogService auditLogService;

    @Transactional
    @Override
    public UserResponse createUser(CreateUserRequest request) {
        if(userRepository.existsByEmail(request.email())){
            throw new AppException(ErrorCode.USER_EXSITED);
        }
        //Tạo user
        User user = User.builder()
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .fullName(request.fullName())
                .birthDate(request.birthDate())
                .phoneNumber(request.phoneNumber())
                .build();
        userRepository.save(user);
        auditLogService.record(user, AuditAction.REGISTER, AuditTargetType.USER, user.getId(), null);
        return toUserResponse(user);
    }

    @Override
    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request) {
        // 1. Tìm user đang đăng nhập (id lấy từ JWT), chỉ cập nhật user ACTIVE
        User user = userRepository.findById(id)
                .filter(found -> found.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        // 2. Đổi email: chỉ kiểm tra trùng khi khác email hiện tại
        if (request.email() != null && !request.email().equals(user.getEmail())) {
            if (userRepository.existsByEmail(request.email())) {
                throw new AppException(ErrorCode.USER_EXSITED);
            }
            user.setEmail(request.email());
        }

        // 3. Cập nhật các trường được gửi lên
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
        // Nếu có cập nhật ảnh đại diện mới
        if (request.avatarUrl() != null) {
            String newAvatarUrl = request.avatarUrl().trim();
            String oldAvatarUrl = user.getAvatarUrl();

            // Nếu người dùng đã có ảnh cũ và ảnh mới khác ảnh cũ -> Tự động dọn dẹp ảnh cũ trên Cloudinary
            if (oldAvatarUrl != null && !oldAvatarUrl.isBlank() && !oldAvatarUrl.equals(newAvatarUrl)) {
                fileService.deleteByUrl(oldAvatarUrl);
            }
            user.setAvatarUrl(newAvatarUrl);
        }

        // 4. Lưu và trả về
        User newUser = userRepository.save(user);
        return toUserResponse(newUser);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> getAllUser(int page, int size, String sortBy, String direction) {
        if (size <= 0 || !SORT_FIELDS.contains(sortBy)) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        Sort sort = direction.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();
        int pageNumber = Math.max(page - 1, 0);
        Pageable pageable = PageRequest.of(pageNumber, size, sort);
        Page<UserResponse> users = userRepository.findAll(pageable).map(this::toUserResponse);
        return new PageResponse<>(
                users.getContent(),
                users.getNumber() + 1,
                users.getSize(),
                users.getTotalElements(),
                users.getTotalPages()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        return toUserResponse(user);
    }

    @Override
    @Transactional(readOnly = true)
    public MyProfileResponse getMe(Long userId) {
        User user = userRepository.findById(userId)
                .filter(found -> found.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        return MyProfileResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .phoneNumber(user.getPhoneNumber())
                .birthDate(user.getBirthDate())
                .bio(user.getBio())
                .avatarUrl(user.getAvatarUrl())
                .role(user.getRole().name())
                .userStatus(user.getStatus().name())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }

    @Override
    @Transactional
    public UserResponse deleteUser(Long id) {
        User user = userRepository.findUserById(id)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        if (user.getStatus() == UserStatus.INACTIVE) {
            throw new AppException(ErrorCode.USER_NOT_FOUND);
        }
        user.setStatus(UserStatus.INACTIVE);
        userRepository.save(user);
        // Xóa mềm cũng như khóa: thu hồi refresh token, token đang dùng hết hiệu lực ngay
        tokenRepository.deleteByUser(user);
        userAccessChecker.evict(id);
        auditLogService.record(AuditAction.USER_DELETED, AuditTargetType.USER, id, user.getEmail());
        return toUserResponse(user);
    }

    private UserResponse toUserResponse(User user){
        return UserResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .phoneNumber(user.getPhoneNumber())
                .bio(user.getBio())
                .avatarUrl(user.getAvatarUrl())
                .role(user.getRole().name())
                .userStatus(user.getStatus().name())
                .createdAt(user.getCreatedAt())
                .build();
    }
}
