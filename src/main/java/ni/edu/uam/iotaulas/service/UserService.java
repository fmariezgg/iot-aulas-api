package ni.edu.uam.iotaulas.service;

import ni.edu.uam.iotaulas.dto.PageResponse;
import ni.edu.uam.iotaulas.dto.UserRequest;
import ni.edu.uam.iotaulas.dto.UserResponse;
import ni.edu.uam.iotaulas.exception.NotFoundException;
import ni.edu.uam.iotaulas.model.AppUser;
import ni.edu.uam.iotaulas.model.Role;
import ni.edu.uam.iotaulas.repository.AppUserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final AuditService audit;

    public UserService(AppUserRepository users, PasswordEncoder encoder, AuditService audit) {
        this.users = users;
        this.encoder = encoder;
        this.audit = audit;
    }

    @Transactional
    public UserResponse create(UserRequest request) {
        // Case-insensitive uniqueness is enforced by the uq_app_user_email index (409 on conflict).
        AppUser saved = users.saveAndFlush(new AppUser(request.name().trim(), request.email().trim(),
                encoder.encode(request.password()), request.role()));
        audit.record(null, "USER_CREATED", "app_user", saved.getId(), "role", saved.getRole().name());
        return toResponse(saved);
    }

    public PageResponse<UserResponse> list(Role role, int page, int size) {
        var pageable = Pagination.of(page, size, Sort.by("id"));
        Page<AppUser> result = role == null ? users.findAll(pageable) : users.findByRole(role, pageable);
        return PageResponse.from(result, this::toResponse);
    }

    public UserResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public UserResponse setActive(Long id, boolean active) {
        AppUser user = find(id);
        user.setActive(active);
        audit.record(null, active ? "USER_ACTIVATED" : "USER_DEACTIVATED", "app_user", id);
        return toResponse(user);
    }

    private AppUser find(Long id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("User", id));
    }

    private UserResponse toResponse(AppUser u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getRole(), u.isActive(), u.getCreatedAt());
    }
}
