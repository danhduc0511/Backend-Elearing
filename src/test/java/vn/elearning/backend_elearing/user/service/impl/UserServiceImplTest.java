package vn.elearning.backend_elearing.user.service.impl;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import vn.elearning.backend_elearing.user.dto.request.CreateUserRequest;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class UserServiceImplTest {

    @Test
    void createUserStoresPasswordAsVerifiableBcryptHash() {
        UserRepository repository = mock(UserRepository.class);
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        UserServiceImpl service = new UserServiceImpl(passwordEncoder, repository);
        String rawPassword = "Student-password-123!";
        CreateUserRequest request = new CreateUserRequest(
                "student@example.com", rawPassword, "Test Student",
                LocalDate.of(2000, 1, 1), null, null);

        service.createUser(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(repository).save(userCaptor.capture());
        String storedPassword = userCaptor.getValue().getPassword();
        assertNotEquals(rawPassword, storedPassword);
        assertTrue(passwordEncoder.matches(rawPassword, storedPassword));
        assertFalse(passwordEncoder.matches("incorrect-password", storedPassword));
    }
}
