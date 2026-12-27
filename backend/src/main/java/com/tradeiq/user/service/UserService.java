package com.tradeiq.user.service;

import com.tradeiq.common.exception.ResourceNotFoundException;
import com.tradeiq.user.dto.UserResponse;
import com.tradeiq.user.entity.User;
import com.tradeiq.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(Long userId) {
        User user = getActiveUserById(userId);
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public User getActiveUserById(Long userId) {
        return userRepository.findById(userId)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
