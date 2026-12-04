package vn.elearning.backend_elearing.personalization.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.enums.CategoryType;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.personalization.dto.request.UpdateLearningProfileRequest;
import vn.elearning.backend_elearing.personalization.dto.response.LearningProfileResponse;
import vn.elearning.backend_elearing.personalization.dto.response.LearningProfileResponse.CategoryItem;
import vn.elearning.backend_elearing.personalization.entity.LearningProfile;
import vn.elearning.backend_elearing.personalization.repository.LearningProfileRepository;
import vn.elearning.backend_elearing.personalization.service.LearningProfileService;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class LearningProfileServiceImpl implements LearningProfileService {

    private final LearningProfileRepository learningProfileRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public LearningProfileResponse getProfile(Long userId) {
        return learningProfileRepository.findByUser_Id(userId)
                .map(LearningProfileServiceImpl::toResponse)
                .orElseGet(LearningProfileServiceImpl::defaultResponse);
    }

    @Override
    @Transactional
    public LearningProfileResponse updateProfile(Long userId, UpdateLearningProfileRequest request) {
        Set<Category> categories = loadCourseCategories(request.categoryIds());

        LearningProfile profile = learningProfileRepository.findByUser_Id(userId)
                .orElseGet(() -> newProfile(userId));
        profile.setTargetLevel(request.targetLevel());
        profile.setWeeklyLessonGoal(request.weeklyLessonGoal());
        profile.getCategories().clear();
        profile.getCategories().addAll(categories);

        return toResponse(learningProfileRepository.save(profile));
    }

    // Mọi id phải là danh mục loại COURSE có tồn tại, sai một id thì từ chối cả yêu cầu
    private Set<Category> loadCourseCategories(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return new HashSet<>();
        }
        List<Category> found = categoryRepository.findAllById(ids);
        boolean allValid = found.size() == ids.size()
                && found.stream().allMatch(c -> c.getCategoryType() == CategoryType.COURSE);
        if (!allValid) {
            throw new AppException(ErrorCode.PROFILE_CATEGORY_INVALID);
        }
        return new HashSet<>(found);
    }

    private LearningProfile newProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        return LearningProfile.builder().user(user).build();
    }

    private static LearningProfileResponse toResponse(LearningProfile profile) {
        List<CategoryItem> categories = profile.getCategories().stream()
                .sorted(Comparator.comparing(Category::getTitle, String.CASE_INSENSITIVE_ORDER))
                .map(c -> new CategoryItem(c.getId(), c.getTitle()))
                .toList();
        return LearningProfileResponse.builder()
                .targetLevel(profile.getTargetLevel())
                .weeklyLessonGoal(profile.getWeeklyLessonGoal())
                .categories(categories)
                .isDefault(false)
                .build();
    }

    private static LearningProfileResponse defaultResponse() {
        return LearningProfileResponse.builder()
                .targetLevel(LearningProfile.DEFAULT_LEVEL)
                .weeklyLessonGoal(LearningProfile.DEFAULT_WEEKLY_GOAL)
                .categories(List.of())
                .isDefault(true)
                .build();
    }
}
